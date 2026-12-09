package com.rtl.spendly.ads

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Google AdMob with Google's consent message (shown to people in the EEA, UK and Switzerland, and
 * anywhere else AdMob's Privacy & messaging settings require). Ads load only once consent allows it.
 */
object Ads {
    var ready by mutableStateOf(false)
        private set
    var privacyOptionsRequired by mutableStateOf(false)
        private set
    private val started = AtomicBoolean(false)
    private var consent: ConsentInformation? = null

    fun gatherConsent(activity: Activity) {
        val info = UserMessagingPlatform.getConsentInformation(activity).also { consent = it }
        info.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { _ ->
                    privacyOptionsRequired = info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                    if (info.canRequestAds()) start(activity.applicationContext)
                }
            },
            { _ -> if (info.canRequestAds()) start(activity.applicationContext) },
        )
        // Consent from an earlier launch: start straight away.
        if (info.canRequestAds()) start(activity.applicationContext)
    }

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { _ ->
            consent?.let { if (it.canRequestAds()) start(activity.applicationContext) }
        }
    }

    private fun start(context: Context) {
        if (!started.compareAndSet(false, true)) return
        CoroutineScope(Dispatchers.IO).launch {
            MobileAds.initialize(context) { }
            withContext(Dispatchers.Main) { ready = true }
        }
    }
}
