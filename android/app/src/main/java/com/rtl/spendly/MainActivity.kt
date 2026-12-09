package com.rtl.spendly

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.rtl.spendly.ads.Ads
import com.rtl.spendly.ui.Root
import com.rtl.spendly.ui.components.LocalApp
import com.rtl.spendly.ui.theme.SpendlyTheme

class MainActivity : FragmentActivity() {
    private val app: AppState by viewModels()
    private var locked by mutableStateOf(false)
    private var backgroundedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { app.phase == Phase.Starting }
        enableEdgeToEdge()
        if (BuildConfig.DEMO) intent.getStringExtra("screen")?.let { s ->
            AppState.demoWelcome = s == "welcome" || s == "signin"
            app.startTab = listOf("home", "spending", "plan", "insights", "you").indexOf(s).coerceAtLeast(0)
            app.demoScreen = s
        }
        if (savedInstanceState == null && app.session.appLock && app.session.token != null) locked = true

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) { backgroundedAt = SystemClock.elapsedRealtime() }
            override fun onStart(owner: LifecycleOwner) {
                app.onForeground()
                // Ask again after 30 seconds away.
                if (app.session.appLock && app.session.token != null && backgroundedAt > 0 && SystemClock.elapsedRealtime() - backgroundedAt > 30_000) locked = true
            }
        })

        Ads.gatherConsent(this)

        setContent {
            SpendlyTheme {
                CompositionLocalProvider(LocalApp provides app) {
                    Root(locked = locked, onUnlock = ::unlock)
                }
            }
        }
    }

    fun unlock() {
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { locked = false }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                // No lock screen set up on the phone any more: don't keep the person out of their own data.
                if (errorCode == BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL || errorCode == BiometricPrompt.ERROR_HW_NOT_PRESENT) locked = false
            }
        })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Spendly")
                .setSubtitle("Use your fingerprint, face or screen lock")
                .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
                .build(),
        )
    }
}
