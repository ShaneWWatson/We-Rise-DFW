package com.riseup.werisedfw.ui

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.preference.ListPreference
import androidx.preference.PreferenceFragmentCompat
import com.riseup.werisedfw.R
import com.riseup.werisedfw.databinding.ActivityPreferencesBinding
import com.riseup.werisedfw.i18n.Languages

/**
 * Hosts the [SettingsFragment] and a back-arrow toolbar.
 *
 * Settings exposed:
 *  - Search radius in miles.
 *  - Whether to include faith-based providers.
 *  - Translation language (defaults to English).
 */
class PreferencesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPreferencesBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        binding = ActivityPreferencesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.prefRoot) { v, insets ->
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

        binding.prefToolbar.setNavigationOnClickListener { finish() }

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.prefContainer, SettingsFragment())
                .commit()
        }
    }

    /** Inflates `preferences.xml` and populates the language picker at runtime. */
    class SettingsFragment : PreferenceFragmentCompat() {

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.preferences, rootKey)

            findPreference<ListPreference>(getString(R.string.pref_language_key))?.apply {
                entries = Languages.entries
                entryValues = Languages.entryValues
                if (value == null) value = "en"
            }
        }
    }
}
