package com.riseup.werisedfw.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

/**
 * One-shot location fetch used at the moment the user taps "Search".
 *
 * Implementation notes:
 *  - Uses the platform [LocationManager] via [LocationManagerCompat] directly,
 *    avoiding `FusedLocationProviderClient` / Google Play Services.
 *  - Handles both Fine and Approximate-only (`ACCESS_COARSE_LOCATION`) grants
 *    by skipping `GPS_PROVIDER` when fine permission is absent.
 *  - Queries enabled providers concurrently so indoor searches succeed via
 *    network/fused fixes instead of blocking solely on GPS.
 *  - The returned [Location] is held in memory only by the caller and is
 *    never written to disk by this class.
 */
object LocationProvider {

    /** Cached fixes within this age are accepted without requesting an update. */
    private const val ACCEPTABLE_AGE_MS = 60_000L
    private const val ACCEPTABLE_AGE_NS = ACCEPTABLE_AGE_MS * 1_000_000L

    /** Hard cap on how long we'll wait for a single update before giving up. */
    private const val SINGLE_UPDATE_TIMEOUT_MS = 15_000L

    /** Returns `true` if `ACCESS_FINE_LOCATION` has been granted. */
    fun hasFinePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    /** Returns `true` if `ACCESS_COARSE_LOCATION` has been granted. */
    fun hasCoarsePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * Returns `true` if either `ACCESS_FINE_LOCATION` or `ACCESS_COARSE_LOCATION`
     * has been granted.
     */
    fun hasPermission(context: Context): Boolean =
        hasFinePermission(context) || hasCoarsePermission(context)

    /**
     * Returns the user's current location, or `null` if permission is missing,
     * no provider is enabled, or no fix arrives within the timeout.
     */
    @SuppressLint("MissingPermission")
    suspend fun fetchOnce(context: Context): Location? {
        if (!hasPermission(context)) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = enabledProviders(lm, context)
        if (providers.isEmpty()) return null

        return mostRecentCachedFix(lm, context, providers)
            ?: requestSingleFix(context, lm, providers)
    }

    // -------------------------------------------------------------------
    // Internals
    // -------------------------------------------------------------------

    /**
     * Returns enabled active location providers permitted for the current grant.
     * On Android 12+, `FUSED_PROVIDER` supports both fine and coarse location
     * without Google Play Services; `GPS_PROVIDER` is skipped for coarse-only grants.
     */
    private fun enabledProviders(lm: LocationManager, context: Context): List<String> {
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            if (hasFinePermission(context)) {
                add(LocationManager.GPS_PROVIDER)
                add(LocationManager.NETWORK_PROVIDER)
            } else if (hasCoarsePermission(context)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
        }
        return candidates.filter { provider ->
            runCatching { lm.isProviderEnabled(provider) }.getOrDefault(false)
        }
    }

    /**
     * Returns the freshest cached fix within [ACCEPTABLE_AGE_NS] using monotonic
     * boot time so wall-clock adjustments cannot accept stale fixes, preferring
     * the smallest positive accuracy radius.
     */
    @SuppressLint("MissingPermission")
    private fun mostRecentCachedFix(
        lm: LocationManager,
        context: Context,
        providers: List<String>,
    ): Location? {
        val cacheProviders = buildList {
            addAll(providers)
            if (hasFinePermission(context) &&
                runCatching { lm.isProviderEnabled(LocationManager.PASSIVE_PROVIDER) }.getOrDefault(false)
            ) {
                add(LocationManager.PASSIVE_PROVIDER)
            }
        }
        val nowNanos = SystemClock.elapsedRealtimeNanos()
        return cacheProviders.asSequence()
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .filter { fix ->
                fix.elapsedRealtimeNanos > 0L &&
                    (nowNanos - fix.elapsedRealtimeNanos) in 0L until ACCEPTABLE_AGE_NS
            }
            .minByOrNull { fix -> if (fix.accuracy <= 0f) Float.MAX_VALUE else fix.accuracy }
    }

    /**
     * Requests a single fix concurrently from all enabled [providers], returning
     * the first non-null result and canceling remaining signals immediately.
     */
    @SuppressLint("MissingPermission")
    private suspend fun requestSingleFix(
        context: Context,
        lm: LocationManager,
        providers: List<String>,
    ): Location? = withTimeoutOrNull(SINGLE_UPDATE_TIMEOUT_MS) {
        suspendCancellableCoroutine { cont ->
            val finished = AtomicBoolean(false)
            val remaining = AtomicInteger(providers.size)
            val signals = providers.map { CancellationSignal() }
            val executor = ContextCompat.getMainExecutor(context)

            fun cancelAll() {
                signals.forEach { signal -> runCatching { signal.cancel() } }
            }

            fun onProviderFailed() {
                if (remaining.decrementAndGet() == 0 &&
                    finished.compareAndSet(false, true) &&
                    cont.isActive
                ) {
                    cont.resume(null)
                }
            }

            cont.invokeOnCancellation { cancelAll() }

            providers.forEachIndexed { index, provider ->
                if (!cont.isActive || finished.get()) return@forEachIndexed
                val signal = signals[index]
                try {
                    LocationManagerCompat.getCurrentLocation(
                        lm,
                        provider,
                        signal,
                        executor,
                    ) { location ->
                        if (location != null) {
                            if (finished.compareAndSet(false, true)) {
                                cancelAll()
                                if (cont.isActive) cont.resume(location)
                            }
                        } else {
                            onProviderFailed()
                        }
                    }
                } catch (_: SecurityException) {
                    onProviderFailed()
                } catch (_: IllegalArgumentException) {
                    onProviderFailed()
                } catch (_: OperationCanceledException) {
                    onProviderFailed()
                }
            }
        }
    }
}
