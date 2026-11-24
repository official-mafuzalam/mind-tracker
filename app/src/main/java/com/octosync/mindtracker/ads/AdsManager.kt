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
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Consent first, ads second. Gathers GDPR/US-state consent with Google UMP and only then
 * initialises the Mobile Ads SDK. Ads are capped at PG content and shown only on the Insights
 * and Journal screens (see AdBanner); never during onboarding, check-in or the lock screen.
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

    private fun initializeIfAllowed(activity: Activity) {
        val info = consentInfo(activity)
        updatePrivacyState(activity)
        if (!info.canRequestAds() || !initStarted.compareAndSet(false, true)) return
        val appContext = activity.applicationContext
        MobileAds.setRequestConfiguration(
            RequestConfiguration.Builder()
                .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_PG)
                .build(),
        )
        scope.launch {
            MobileAds.initialize(appContext) { _ready.value = true }
        }
    }
}
