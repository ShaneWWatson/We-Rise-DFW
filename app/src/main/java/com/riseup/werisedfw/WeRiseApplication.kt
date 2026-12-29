package com.riseup.werisedfw

import android.app.Application
import org.osmdroid.config.Configuration
import java.io.File

/**
 * Application entry point.
 *
 * Configures OSMDroid using a dedicated private preferences file (excluded from
 * backups), sets the polite app user-agent, and directs all tile caches to
 * app-private `cacheDir` so map caches are never included in backups. No
 * analytics SDKs or location reads are triggered by app code at startup.
 */
class WeRiseApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        val osmPrefs = getSharedPreferences(AppConstants.OSMDROID_PREFS_NAME, MODE_PRIVATE)
        val osmRoot = File(cacheDir, "osmdroid").apply { mkdirs() }
        val osmTiles = File(osmRoot, "tiles").apply { mkdirs() }
        Configuration.getInstance().apply {
            // Apply before load() so first launch never probes external storage or creates filesDir/osmdroid.
            userAgentValue = AppConstants.USER_AGENT
            osmdroidBasePath = osmRoot
            osmdroidTileCache = osmTiles
            load(this@WeRiseApplication, osmPrefs)
            // Re-apply after load() so persisted values never override our user-agent or cache paths.
            userAgentValue = AppConstants.USER_AGENT
            osmdroidBasePath = osmRoot
            osmdroidTileCache = osmTiles
        }
    }
}
