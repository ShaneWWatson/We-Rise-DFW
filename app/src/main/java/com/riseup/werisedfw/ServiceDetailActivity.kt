package com.riseup.werisedfw

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import com.riseup.werisedfw.data.AppDatabase
import com.riseup.werisedfw.data.SeedData
import com.riseup.werisedfw.data.Service
import com.riseup.werisedfw.databinding.ActivityServiceDetailBinding
import com.riseup.werisedfw.i18n.TranslatorFactory
import com.riseup.werisedfw.util.HoursParser
import com.riseup.werisedfw.util.OpenStatus
import com.riseup.werisedfw.util.PhoneUtil
import com.riseup.werisedfw.util.UrlValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Detail screen for a single provider.
 *
 * Loads the [Service] from the local cache (falling back to [SeedData] if not yet
 * synced), translates it on the fly if a non-English language is selected, and
 * renders actionable buttons for **Directions**, **Call**, and **Visit website**.
 */
class ServiceDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityServiceDetailBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        binding = ActivityServiceDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.detailRoot) { v, insets ->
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

        binding.detailToolbar.setNavigationOnClickListener { finish() }

        val id = intent.getStringExtra(EXTRA_SERVICE_ID)
        if (id == null) {
            finish()
            return
        }

        lifecycleScope.launch { loadAndBind(id) }
    }

    // -------------------------------------------------------------------
    // Data loading + translation
    // -------------------------------------------------------------------

    private suspend fun loadAndBind(id: String) {
        val raw = withContext(Dispatchers.IO) {
            AppDatabase.get(this@ServiceDetailActivity).services().getById(id)
                ?: SeedData.all().find { it.id == id }
        }
        if (raw == null) {
            Toast.makeText(this, R.string.service_not_found, Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val isNonNavigable = AppConstants.isNonNavigableAddress(raw.address)

        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val langCode = prefs.getString(getString(R.string.pref_language_key), "en") ?: "en"
        val service = if (langCode.equals("en", ignoreCase = true)) {
            raw
        } else {
            TranslatorFactory.get(this).translateService(raw, langCode)
        }

        bind(service, isNonNavigable)
    }

    // -------------------------------------------------------------------
    // View binding
    // -------------------------------------------------------------------

    private fun bind(service: Service, isNonNavigable: Boolean) {
        bindHeader(service)
        bindDescription(service)
        bindAddressBlock(service, isNonNavigable)
        bindPhoneBlock(service)
        bindWebsiteBlock(service)
        binding.detailContent.visibility = View.VISIBLE
    }

    private fun bindHeader(service: Service) {
        binding.detailName.text = service.name

        val (dotRes, labelRes) = when (HoursParser.statusAt(service.hours)) {
            OpenStatus.OPEN -> R.drawable.ic_dot_open to R.string.open_now
            OpenStatus.CLOSED -> R.drawable.ic_dot_closed to R.string.closed
            OpenStatus.UNKNOWN -> R.drawable.ic_dot_unknown to R.string.hours_unknown
        }
        binding.detailStatusDot.setImageResource(dotRes)
        binding.detailStatusLabel.setText(labelRes)

        binding.detailFaithBadge.visibility =
            if (service.faithBased) View.VISIBLE else View.GONE
    }

    private fun bindDescription(service: Service) {
        binding.detailBlurb.text = service.blurb
        binding.detailHours.text = HoursParser.pretty(
            hoursString = service.hours,
            unknownLabel = getString(R.string.hours_unknown_detail),
            closedLabel = getString(R.string.closed),
        )
    }

    private fun bindAddressBlock(service: Service, isNonNavigable: Boolean) {
        binding.detailAddress.text = service.address
        if (isNonNavigable) {
            binding.detailAddress.setTextColor(ContextCompat.getColor(this, R.color.light_gray))
            binding.detailAddress.setOnClickListener(null)
            binding.detailAddress.isClickable = false
            binding.buttonDirections.visibility = View.GONE
            return
        }
        binding.detailAddress.setTextColor(ContextCompat.getColor(this, R.color.brand_red_light))
        binding.detailAddress.setOnClickListener { openMap(service, isNonNavigable) }
        binding.buttonDirections.visibility = View.VISIBLE
        binding.buttonDirections.setOnClickListener { openMap(service, isNonNavigable) }
    }

    private fun bindPhoneBlock(service: Service) {
        if (service.phone.isNullOrBlank()) {
            binding.detailPhone.visibility = View.GONE
            binding.buttonCall.visibility = View.GONE
            binding.detailPhoneLabel.visibility = View.GONE
            return
        }
        binding.detailPhone.visibility = View.VISIBLE
        binding.buttonCall.visibility = View.VISIBLE
        binding.detailPhoneLabel.visibility = View.VISIBLE
        binding.detailPhone.text = service.phone
        binding.detailPhone.setOnClickListener { dial(service.phone) }
        binding.buttonCall.setOnClickListener { dial(service.phone) }
    }

    private fun bindWebsiteBlock(service: Service) {
        if (service.website.isNullOrBlank()) {
            binding.detailWebsite.visibility = View.GONE
            binding.detailWebsiteLabel.visibility = View.GONE
            binding.buttonWebsite.visibility = View.GONE
            return
        }
        binding.detailWebsite.visibility = View.VISIBLE
        binding.detailWebsiteLabel.visibility = View.VISIBLE
        binding.buttonWebsite.visibility = View.VISIBLE
        binding.detailWebsite.text = service.website
        val click = View.OnClickListener { openUrl(service.website) }
        binding.detailWebsite.setOnClickListener(click)
        binding.buttonWebsite.setOnClickListener(click)
    }

    // -------------------------------------------------------------------
    // Outbound intents
    // -------------------------------------------------------------------

    private fun dial(phone: String) {
        val sanitized = PhoneUtil.extractDialableNumber(phone)
        if (sanitized == null) {
            Toast.makeText(this, R.string.invalid_phone_number, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_DIAL, "tel:$sanitized".toUri()))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_phone_app, Toast.LENGTH_SHORT).show()
        }
    }

    private fun openUrl(url: String) {
        val normalized = UrlValidator.normalizeWebUrl(url)
        if (normalized == null) {
            Toast.makeText(this, R.string.invalid_website_url, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, normalized.toUri()))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_browser_app, Toast.LENGTH_SHORT).show()
        }
    }

    private fun openMap(service: Service, isNonNavigable: Boolean) {
        if (isNonNavigable || AppConstants.isNonNavigableAddress(service.address)) return
        val q = Uri.encode(service.address)
        val geoUri = "geo:${service.latitude},${service.longitude}?q=$q"
        try {
            startActivity(Intent(Intent.ACTION_VIEW, geoUri.toUri()))
            return
        } catch (_: ActivityNotFoundException) {
            // No map app; try the web fallback below.
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, "https://maps.google.com/?q=$q".toUri()))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_map_app, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        /** Intent extra key for the service ID string. */
        const val EXTRA_SERVICE_ID = "service_id"
    }
}
