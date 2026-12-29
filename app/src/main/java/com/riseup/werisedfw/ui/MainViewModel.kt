package com.riseup.werisedfw.ui

import android.app.Application
import android.content.SharedPreferences
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.preference.PreferenceManager
import com.riseup.werisedfw.AppConstants
import com.riseup.werisedfw.R
import com.riseup.werisedfw.data.AppDatabase
import com.riseup.werisedfw.data.Category
import com.riseup.werisedfw.data.DfwBounds
import com.riseup.werisedfw.data.SeedData
import com.riseup.werisedfw.i18n.TranslatorFactory
import com.riseup.werisedfw.location.LocationProvider
import com.riseup.werisedfw.online.OverpassFailureReason
import com.riseup.werisedfw.online.OverpassRefresher
import com.riseup.werisedfw.online.OverpassResult
import com.riseup.werisedfw.util.ServiceFilter
import com.riseup.werisedfw.util.ServiceWithDistance
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.util.GeoPoint
import kotlin.coroutines.coroutineContext

/** Immutable UI state rendered by [MainActivity] and all [ServiceListFragment] tabs. */
data class MainUiState(
    val resultsByCategory: Map<Category, List<ServiceWithDistance>> = emptyMap(),
    val hasSearched: Boolean = false,
    val isSearching: Boolean = false,
    val isOnlineSearching: Boolean = false,
    val isOutOfRange: Boolean = false,
    val userLocation: GeoPoint? = null,
    val radiusMiles: Int = 5,
    val mapCenterTrigger: Int = 0,
)

/** One-shot events emitted by [MainViewModel] to [MainActivity]. */
sealed interface MainUiEvent {
    data object NoLocation : MainUiEvent
    data class OnlineSearchAdded(val count: Int) : MainUiEvent
    data object OnlineSearchNone : MainUiEvent
    data class OnlineSearchFailed(val reason: OverpassFailureReason) : MainUiEvent
}

/**
 * Shared state holder for the main screen and its three category tabs.
 *
 * Keeps search results and the transient in-memory location alive across
 * configuration changes (rotation, foldable/tablet resizing) and tab switches.
 * Location is never written to disk or SavedStateHandle.
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(appContext)

    private val _uiState = MutableStateFlow(MainUiState(radiusMiles = readRadiusMiles()))
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<MainUiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<MainUiEvent> = _events.asSharedFlow()

    private val radiusKey = appContext.getString(R.string.pref_radius_key)
    private val faithKey = appContext.getString(R.string.pref_faith_key)
    private val languageKey = appContext.getString(R.string.pref_language_key)

    private var searchJob: Job? = null
    private var onlineJob: Job? = null
    private var pendingPrefsRefresh: Boolean = false

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            radiusKey,
            faithKey,
            languageKey,
            -> onPreferencesChanged()
        }
    }

    /** Tracks which [MainUiState.mapCenterTrigger] has already been applied to the map. */
    var lastCenteredTrigger: Int = 0

    /** Transient in-memory map viewport preserved across configuration changes only. */
    var savedMapCenter: GeoPoint? = null
    var savedMapZoom: Double? = null

    init {
        prefs.registerOnSharedPreferenceChangeListener(prefsListener)
        // Keep bundled seed rows synchronized in Room so newly added providers
        // always resolve when tapped in ServiceDetailActivity.
        viewModelScope.launch(Dispatchers.IO) {
            AppDatabase.get(appContext).services().syncSeedServices(SeedData.all())
        }
    }

    override fun onCleared() {
        prefs.unregisterOnSharedPreferenceChangeListener(prefsListener)
    }

    /**
     * Runs the local search pipeline (seed + cached Overpass rows).
     *
     * @param useLastLocation When `true`, skips GPS and reuses the in-memory location.
     * @param forceCenter When `true`, instructs the map to animate to the user's location.
     */
    fun runLocalSearch(useLastLocation: Boolean, forceCenter: Boolean = !useLastLocation) {
        searchJob?.cancel()
        val launched = viewModelScope.launch(start = CoroutineStart.LAZY) {
            val myJob = coroutineContext.job
            _uiState.update { it.copy(isSearching = true) }
            try {
                performLocalSearch(useLastLocation = useLastLocation, forceCenter = forceCenter)
            } finally {
                if (searchJob === myJob) {
                    _uiState.update { it.copy(isSearching = false) }
                }
            }
        }
        searchJob = launched
        launched.start()
    }

    /**
     * Fetches the user's location once (for DFW bounds check and filtering),
     * refreshes the Overpass cache using the fixed [DfwBounds] rectangle,
     * merges new entries, and re-runs the local search pipeline.
     */
    fun runOnlineSearch() {
        onlineJob?.cancel()
        searchJob?.cancel()
        pendingPrefsRefresh = false
        val launched = viewModelScope.launch(start = CoroutineStart.LAZY) {
            val myJob = coroutineContext.job
            _uiState.update { it.copy(isOnlineSearching = true) }
            try {
                val loc = LocationProvider.fetchOnce(appContext)?.let {
                    GeoPoint(it.latitude, it.longitude)
                }
                if (loc == null) {
                    _events.tryEmit(MainUiEvent.NoLocation)
                    return@launch
                }
                if (!DfwBounds.contains(loc.latitude, loc.longitude)) {
                    _uiState.update {
                        it.copy(
                            isOutOfRange = true,
                            userLocation = null,
                            hasSearched = false,
                            resultsByCategory = emptyMap(),
                        )
                    }
                    return@launch
                }

                val result = OverpassRefresher.searchDfw()
                val services = when (result) {
                    is OverpassResult.Success -> result.services
                    is OverpassResult.Failure -> {
                        _events.tryEmit(MainUiEvent.OnlineSearchFailed(result.reason))
                        return@launch
                    }
                }

                val added = withContext(Dispatchers.IO) {
                    AppDatabase.get(appContext).services().mergeOnlineServices(services)
                }
                if (added > 0) {
                    _events.tryEmit(MainUiEvent.OnlineSearchAdded(added))
                } else {
                    _events.tryEmit(MainUiEvent.OnlineSearchNone)
                }

                performLocalSearch(useLastLocation = true, forceCenter = true, locationOverride = loc)
            } finally {
                if (onlineJob === myJob) {
                    _uiState.update { it.copy(isOnlineSearching = false) }
                    if (pendingPrefsRefresh) {
                        pendingPrefsRefresh = false
                        val state = _uiState.value
                        if (state.hasSearched && state.userLocation != null) {
                            runLocalSearch(useLastLocation = true, forceCenter = false)
                        }
                    }
                }
            }
        }
        onlineJob = launched
        launched.start()
    }

    /** Re-filters existing results when radius, faith-based, or language preferences change. */
    fun onPreferencesChanged() {
        if (onlineJob?.isActive == true) {
            pendingPrefsRefresh = true
            return
        }
        val state = _uiState.value
        if (state.hasSearched && state.userLocation != null) {
            runLocalSearch(useLastLocation = true, forceCenter = false)
        }
    }

    private suspend fun performLocalSearch(
        useLastLocation: Boolean,
        forceCenter: Boolean,
        locationOverride: GeoPoint? = null,
    ) {
        val existingLocation = _uiState.value.userLocation
        val location = locationOverride ?: if (useLastLocation && existingLocation != null) {
            existingLocation
        } else {
            LocationProvider.fetchOnce(appContext)?.let { GeoPoint(it.latitude, it.longitude) }
        }

        if (location == null) {
            _events.tryEmit(MainUiEvent.NoLocation)
            return
        }

        val lat = location.latitude
        val lon = location.longitude

        if (!DfwBounds.contains(lat, lon)) {
            _uiState.update {
                it.copy(
                    isOutOfRange = true,
                    userLocation = null,
                    hasSearched = false,
                    resultsByCategory = emptyMap(),
                )
            }
            return
        }

        val radiusMiles = readRadiusMiles()
        val includeFaith = prefs.getBoolean(faithKey, true)
        val langCode = prefs.getString(languageKey, "en") ?: "en"

        val cachedOnline = withContext(Dispatchers.IO) {
            AppDatabase.get(appContext).services().getBySource(AppConstants.SOURCE_OVERPASS)
        }
        val combinedRaw = (SeedData.all() + cachedOnline).distinctBy { it.id }

        // Filter BEFORE translating so we never waste work on excluded/out-of-radius rows.
        val filtered = ServiceFilter.computeResults(
            services = combinedRaw,
            lat = lat,
            lon = lon,
            radiusMiles = radiusMiles,
            includeFaith = includeFaith,
        )

        val finalResults = if (langCode.equals("en", ignoreCase = true)) {
            filtered
        } else {
            val translator = TranslatorFactory.get(appContext)
            val modelReady = translator.prepare(langCode)
            filtered.mapValues { (_, items) ->
                items.map { item ->
                    item.copy(
                        service = translator.translateService(
                            service = item.service,
                            langCode = langCode,
                            allowUpstream = modelReady,
                        ),
                    )
                }
            }
        }

        _uiState.update { current ->
            current.copy(
                resultsByCategory = finalResults,
                hasSearched = true,
                isOutOfRange = false,
                userLocation = location,
                radiusMiles = radiusMiles,
                mapCenterTrigger = if (forceCenter) {
                    current.mapCenterTrigger + 1
                } else {
                    current.mapCenterTrigger
                },
            )
        }
    }

    private fun readRadiusMiles(): Int =
        prefs.getInt(radiusKey, 5)
}
