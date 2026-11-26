package com.octosync.mindtracker.ads

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import com.octosync.mindtracker.remote.RemoteConfig
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Consent first, ads second. Gathers GDPR/US-state consent with Google UMP and only then
 * initialises the Mobile Ads SDK. Ads are off until the server config switches them on; while
 * off, neither the consent form nor the SDK is started. The server also sets the content rating
 * (PG by default). Ads show only on the Insights and Journal screens (see AdBanner);
 * never during onboarding, check-in or the lock screen.
 */
object AdsManager {
    private val initStarted = AtomicBoolean(false)
    private val gatherStarted = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _ready = MutableStateFlow(false)
    /** True once ads may be requested. */
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)
    /** Whether Settings must offer a "Privacy choices" entry (required by UMP in some regions). */
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    private fun consentInfo(context: Context): ConsentInformation =
        UserMessagingPlatform.getConsentInformation(context)

    /** Call from the main screen after onboarding. Safe to call repeatedly. */
    fun gatherConsent(activity: Activity) {
        if (!gatherStarted.compareAndSet(false, true)) return
        val info = consentInfo(activity)
        val params = ConsentRequestParameters.Builder().build()
        info.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    updatePrivacyState(activity)
                    initializeIfAllowed(activity)
                }
            },
            { initializeIfAllowed(activity) },
        )
        // Consent from a previous session lets us start right away
        initializeIfAllowed(activity)
    }

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { updatePrivacyState(activity) }
    }

    private fun updatePrivacyState(context: Context) {
        _privacyOptionsRequired.value = consentInfo(context).privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    /**
     * Follow the server's ad settings. While ads are switched off remotely the SDK is not even
     * initialised; switching them back on starts it as soon as consent allows.
     */
    fun attach(context: Context, config: StateFlow<RemoteConfig>) {
        val appContext = context.applicationContext
        scope.launch {
            config.map { it.ads.enabled to it.ads.maxContentRating }
                .distinctUntilChanged()
                .collect { (enabled, rating) ->
                    adsWanted = enabled
                    contentRating = rating
                    if (initStarted.get()) applyRequestConfiguration()
                    if (enabled) initializeIfAllowed(appContext)
                }
        }
    }

    @Volatile private var adsWanted = false
    @Volatile private var contentRating = "PG"

    private fun applyRequestConfiguration() {
        val rating = when (contentRating) {
            "G" -> RequestConfiguration.MAX_AD_CONTENT_RATING_G
            "T" -> RequestConfiguration.MAX_AD_CONTENT_RATING_T
            "MA" -> RequestConfiguration.MAX_AD_CONTENT_RATING_MA
            else -> RequestConfiguration.MAX_AD_CONTENT_RATING_PG
        }
        MobileAds.setRequestConfiguration(
            RequestConfiguration.Builder().setMaxAdContentRating(rating).build(),
        )
    }

    private fun initializeIfAllowed(context: Context) {
        val info = consentInfo(context)
        updatePrivacyState(context)
        if (!adsWanted || !info.canRequestAds() || !initStarted.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        applyRequestConfiguration()
        scope.launch {
            MobileAds.initialize(appContext) { _ready.value = true }
        }
    }
}
