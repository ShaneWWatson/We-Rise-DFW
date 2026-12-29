package com.riseup.werisedfw

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.core.text.htmlEncode
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.preference.PreferenceManager
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayoutMediator
import com.riseup.werisedfw.data.Category
import com.riseup.werisedfw.data.DfwBounds
import com.riseup.werisedfw.data.Service
import com.riseup.werisedfw.databinding.ActivityMainBinding
import com.riseup.werisedfw.location.LocationProvider
import com.riseup.werisedfw.online.OverpassFailureReason
import com.riseup.werisedfw.ui.MainUiEvent
import com.riseup.werisedfw.ui.MainUiState
import com.riseup.werisedfw.ui.MainViewModel
import com.riseup.werisedfw.ui.PreferencesActivity
import com.riseup.werisedfw.ui.ServicePagerAdapter
import com.riseup.werisedfw.util.HoursParser
import com.riseup.werisedfw.util.OpenStatus
import com.riseup.werisedfw.util.ServiceWithDistance
import kotlinx.coroutines.launch
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.infowindow.InfoWindow

/**
 * Main screen.
 *
 * Layout: a map fills the top half (or left side in landscape); three tabs
 * (Food / Clothing / Shelter) and a list of providers fill the remaining space.
 * Two buttons sit above the footer:
 *  - **Search** runs the local pipeline (seed + cached online results),
 *    re-reading the user's location once.
 *  - **Find more online** queries the OpenStreetMap Overpass API over the fixed
 *    DFW bounding box (no user coordinates sent) and merges results into Room.
 */
class MainActivity : AppCompatActivity() {

    private enum class PendingAction {
        LOCAL_SEARCH,
        ONLINE_SEARCH,
    }

    private lateinit var binding: ActivityMainBinding
    private lateinit var pagerAdapter: ServicePagerAdapter
    private lateinit var prefs: SharedPreferences

    private val viewModel: MainViewModel by viewModels()

    private var activeDialog: AlertDialog? = null
    private var pendingPermissionAction: PendingAction? = null
    private var rationaleShownBeforeRequest: Boolean = false
    private var lastRenderedCategory: Category? = null
    private var lastRenderedResults: Map<Category, List<ServiceWithDistance>>? = null
    private var lastRenderedLocation: GeoPoint? = null
    private var lastRenderedRadiusMiles: Int = -1
    private var lastRenderedHasSearched: Boolean = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        val action = pendingPermissionAction ?: PendingAction.LOCAL_SEARCH
        pendingPermissionAction = null
        val wasPreviouslyRequested = prefs.getBoolean(PREF_LOCATION_REQUESTED, false)
        prefs.edit { putBoolean(PREF_LOCATION_REQUESTED, true) }
        if (granted.values.any { it }) {
            rationaleShownBeforeRequest = false
            dispatchAction(action)
        } else {
            val permanentlyDenied =
                !shouldShowLocationRationale() &&
                    (rationaleShownBeforeRequest || wasPreviouslyRequested)
            rationaleShownBeforeRequest = false
            if (permanentlyDenied) {
                showPermissionSettingsDialog()
            } else {
                Toast.makeText(this, R.string.permission_required_title, Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        pendingPermissionAction = savedInstanceState
            ?.getString(STATE_PENDING_ACTION)
            ?.let { name -> PendingAction.entries.find { it.name == name } }
        rationaleShownBeforeRequest =
            savedInstanceState?.getBoolean(STATE_RATIONALE_SHOWN, false) ?: false

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            v.updatePadding(
                left = systemBars.left,
                top = systemBars.top,
                right = systemBars.right,
                bottom = systemBars.bottom,
            )
            insets
        }

        prefs = PreferenceManager.getDefaultSharedPreferences(this)

        setSupportActionBar(binding.toolbar)
        setupMap()
        setupTabs()
        setupSearchButtons()
        observeViewModel()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        pendingPermissionAction?.let { outState.putString(STATE_PENDING_ACTION, it.name) }
        outState.putBoolean(STATE_RATIONALE_SHOWN, rationaleShownBeforeRequest)
    }

    override fun onDestroy() {
        activeDialog?.dismiss()
        activeDialog = null
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        binding.mapView.onResume()
    }

    override fun onPause() {
        if (binding.mapView.width > 0 && binding.mapView.height > 0) {
            val center = binding.mapView.mapCenter
            viewModel.savedMapCenter = GeoPoint(center.latitude, center.longitude)
            viewModel.savedMapZoom = binding.mapView.zoomLevelDouble
        }
        super.onPause()
        binding.mapView.onPause()
    }

    // -------------------------------------------------------------------
    // Setup
    // -------------------------------------------------------------------

    private fun setupMap() {
        binding.mapView.setTileSource(TileSourceFactory.MAPNIK)
        binding.mapView.setMultiTouchControls(true)
        binding.mapView.controller.setZoom(viewModel.savedMapZoom ?: 10.0)
        binding.mapView.controller.setCenter(
            viewModel.savedMapCenter ?: GeoPoint(DfwBounds.centerLat, DfwBounds.centerLon),
        )

        val copyrightOverlay = CopyrightOverlay(this).apply {
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.light_gray))
            setAlignBottom(false)
            setAlignRight(true)
        }
        binding.mapView.overlays.add(copyrightOverlay)
    }

    private fun setupTabs() {
        pagerAdapter = ServicePagerAdapter(this)
        binding.viewPager.adapter = pagerAdapter

        TabLayoutMediator(binding.tabLayout, binding.viewPager) { tab, position ->
            tab.text = when (position) {
                0 -> getString(R.string.tab_food)
                1 -> getString(R.string.tab_clothing)
                else -> getString(R.string.tab_shelter)
            }
        }.attach()

        binding.viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                renderMapIfChanged(viewModel.uiState.value, forceRecenter = false)
            }
        })
    }

    private fun setupSearchButtons() {
        binding.searchButton.setOnClickListener { handleActionClick(PendingAction.LOCAL_SEARCH) }
        binding.onlineSearchButton.setOnClickListener { handleActionClick(PendingAction.ONLINE_SEARCH) }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state -> renderState(state) }
                }
                launch {
                    viewModel.events.collect { event -> handleEvent(event) }
                }
            }
        }
    }

    // -------------------------------------------------------------------
    // Actions & permissions
    // -------------------------------------------------------------------

    private fun shouldShowLocationRationale(): Boolean =
        ActivityCompat.shouldShowRequestPermissionRationale(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) || ActivityCompat.shouldShowRequestPermissionRationale(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )

    private fun handleActionClick(action: PendingAction) {
        if (!LocationProvider.hasPermission(this)) {
            promptForLocationPermission(action)
            return
        }
        dispatchAction(action)
    }

    private fun dispatchAction(action: PendingAction) {
        when (action) {
            PendingAction.LOCAL_SEARCH -> viewModel.runLocalSearch(useLastLocation = false)
            PendingAction.ONLINE_SEARCH -> viewModel.runOnlineSearch()
        }
    }

    private fun promptForLocationPermission(action: PendingAction) {
        pendingPermissionAction = action
        activeDialog?.dismiss()
        activeDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.permission_required_title)
            .setMessage(R.string.permission_required_message)
            .setPositiveButton(R.string.grant) { _, _ ->
                rationaleShownBeforeRequest = shouldShowLocationRationale()
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            }
            .setNegativeButton(R.string.cancel) { _, _ ->
                pendingPermissionAction = null
            }
            .setOnCancelListener {
                pendingPermissionAction = null
            }
            .show()
    }

    private fun showPermissionSettingsDialog() {
        activeDialog?.dismiss()
        activeDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.permission_required_title)
            .setMessage(R.string.permission_permanently_denied_message)
            .setPositiveButton(R.string.permission_settings) { _, _ ->
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    "package:$packageName".toUri(),
                )
                try {
                    startActivity(intent)
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(this, R.string.permission_required_title, Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    // -------------------------------------------------------------------
    // Rendering
    // -------------------------------------------------------------------

    private fun renderState(state: MainUiState) {
        binding.outOfRangeBox.visibility = if (state.isOutOfRange) View.VISIBLE else View.GONE

        binding.searchButton.isEnabled = !state.isSearching && !state.isOnlineSearching
        binding.searchButton.setText(
            if (state.isSearching) R.string.searching else R.string.search,
        )

        binding.onlineSearchButton.isEnabled = !state.isOnlineSearching && !state.isSearching
        binding.onlineSearchButton.setText(
            if (state.isOnlineSearching) R.string.online_search_progress else R.string.online_search,
        )

        val shouldRecenter = state.mapCenterTrigger != viewModel.lastCenteredTrigger
        renderMapIfChanged(state, forceRecenter = shouldRecenter)
        if (shouldRecenter) {
            viewModel.lastCenteredTrigger = state.mapCenterTrigger
        }
    }

    private fun handleEvent(event: MainUiEvent) {
        when (event) {
            MainUiEvent.NoLocation -> showToast(getString(R.string.no_location))
            is MainUiEvent.OnlineSearchAdded -> showToast(
                resources.getQuantityString(R.plurals.online_search_added, event.count, event.count),
            )
            MainUiEvent.OnlineSearchNone -> showToast(getString(R.string.online_search_none))
            is MainUiEvent.OnlineSearchFailed -> {
                val res = when (event.reason) {
                    OverpassFailureReason.RATE_LIMITED -> R.string.online_search_rate_limited
                    OverpassFailureReason.NETWORK_ERROR,
                    OverpassFailureReason.SERVER_ERROR,
                    OverpassFailureReason.INVALID_RESPONSE,
                    -> R.string.online_search_failed
                }
                showToast(getString(res))
            }
        }
    }

    private fun renderMapIfChanged(state: MainUiState, forceRecenter: Boolean) {
        val category = pagerAdapter.categoryForPosition(binding.viewPager.currentItem)
        val overlaysChanged = category != lastRenderedCategory ||
            state.resultsByCategory != lastRenderedResults ||
            state.userLocation != lastRenderedLocation ||
            state.radiusMiles != lastRenderedRadiusMiles ||
            state.hasSearched != lastRenderedHasSearched

        if (!overlaysChanged && !forceRecenter) return

        if (overlaysChanged) {
            InfoWindow.closeAllInfoWindowsOn(binding.mapView)
            binding.mapView.overlays.removeAll { it is Marker || it is Polygon }

            state.userLocation?.let { userLoc ->
                val circle = Polygon(binding.mapView).apply {
                    points = Polygon.pointsAsCircle(userLoc, state.radiusMiles * METERS_PER_MILE)
                    fillPaint.color = ContextCompat.getColor(this@MainActivity, R.color.radius_fill)
                    outlinePaint.color = ContextCompat.getColor(this@MainActivity, R.color.brand_red)
                    outlinePaint.strokeWidth = 2f
                    infoWindow = null
                }
                binding.mapView.overlays.add(circle)
            }

            if (state.hasSearched) {
                for (entry in state.resultsByCategory[category].orEmpty()) {
                    if (!entry.isConfidential) {
                        binding.mapView.overlays.add(buildMarker(entry.service))
                    }
                }
            }

            lastRenderedCategory = category
            lastRenderedResults = state.resultsByCategory
            lastRenderedLocation = state.userLocation
            lastRenderedRadiusMiles = state.radiusMiles
            lastRenderedHasSearched = state.hasSearched
            binding.mapView.invalidate()
        }

        if (forceRecenter) {
            state.userLocation?.let { binding.mapView.controller.animateTo(it) }
        }
    }

    /** Creates an OSMDroid [Marker] for [svc] with an open/closed/unknown icon and info window. */
    private fun buildMarker(svc: Service): Marker {
        val iconRes = when (HoursParser.statusAt(svc.hours)) {
            OpenStatus.OPEN -> R.drawable.ic_dot_open
            OpenStatus.CLOSED -> R.drawable.ic_dot_closed
            OpenStatus.UNKNOWN -> R.drawable.ic_dot_unknown
        }
        return Marker(binding.mapView).apply {
            position = GeoPoint(svc.latitude, svc.longitude)
            title = svc.name
            snippet = svc.address.htmlEncode()
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            icon = ContextCompat.getDrawable(this@MainActivity, iconRes)
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    // -------------------------------------------------------------------
    // Options menu
    // -------------------------------------------------------------------

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_settings -> {
            startActivity(Intent(this, PreferencesActivity::class.java))
            true
        }
        else -> super.onOptionsItemSelected(item)
    }

    private companion object {
        const val METERS_PER_MILE = 1609.34
        const val STATE_PENDING_ACTION = "pending_permission_action"
        const val STATE_RATIONALE_SHOWN = "rationale_shown_before_request"
        const val PREF_LOCATION_REQUESTED = "pref_location_permission_requested"
    }
}
