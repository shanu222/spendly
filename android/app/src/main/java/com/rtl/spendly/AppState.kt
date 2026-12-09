package com.rtl.spendly

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rtl.spendly.data.Api
import com.rtl.spendly.data.ApiException
import com.rtl.spendly.data.Category
import com.rtl.spendly.data.Expense
import com.rtl.spendly.data.FbSession
import com.rtl.spendly.data.FirebaseAuth
import com.rtl.spendly.data.GoogleSignIn
import com.rtl.spendly.data.Session
import com.rtl.spendly.data.User
import com.rtl.spendly.work.BillReminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

enum class Phase { Starting, Offline, SignedOut, Onboarding, Ready }

/** What the expense screen should open with. */
sealed interface EditorRequest {
    data object Blank : EditorRequest
    data class Edit(val expense: Expense) : EditorRequest
    data class Scan(val uri: Uri) : EditorRequest
}

/** Result of an email sign-in or sign-up. */
enum class AuthOutcome { SignedIn, NeedsVerification }

private const val USE_GOOGLE = "This email is registered with Google. Please use Continue with Google."

class AppState(app: Application) : AndroidViewModel(app) {
    val session = Session(app)
    val api = Api(session) { msg -> viewModelScope.launch(Dispatchers.Main) { if (phase != Phase.SignedOut) { toSignedOut(); toast(msg) } } }
    private val firebase = FirebaseAuth(app, api.http)

    var phase by mutableStateOf(Phase.Starting)

        private set
    var user by mutableStateOf<User?>(null)
        private set
    var aiEnabled by mutableStateOf(false)
        private set
    /** Ads switched on in the admin panel. */
    var adsEnabled by mutableStateOf(false)
        private set

    var categories by mutableStateOf<List<Category>>(emptyList())
        private set
    /** Bumped whenever data changes, so open screens reload. */
    var version by mutableIntStateOf(0)
        private set
    var hideAmounts by mutableStateOf(session.hideAmounts)
        private set
    var editor by mutableStateOf<EditorRequest?>(null)

    val messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    fun toast(text: String) { messages.tryEmit(text) }

    val currency: String get() = user?.currency ?: "PKR"
    val activeCategories: List<Category> get() = categories.filter { !it.archived }
    fun category(id: Long?): Category? = id?.let { i -> categories.firstOrNull { it.id == i } }

    /** Demo build: which tab or screen to open (for screenshots). */
    var startTab = 0
    var demoScreen: String? = null

    init {
        if (BuildConfig.DEMO) session.token = if (demoWelcome) null else "demo"
        boot()
    }

    companion object { var demoWelcome = false }

    fun boot() {
        if (session.token == null) { phase = Phase.SignedOut; return }
        if (session.billReminders) BillReminders.schedule(getApplication())
        session.cachedUser?.let { applyUser(it) }
        viewModelScope.launch { loadCategories() }
        viewModelScope.launch {
            try {
                val me = api.me()
                aiEnabled = me.ai; adsEnabled = me.ads
                applyUser(me.user)
                if (categories.isEmpty()) loadCategories()
            } catch (e: ApiException) {
                if (session.token == null) return@launch
                if (user == null) phase = Phase.Offline
            }
        }
    }

    private fun applyUser(u: User) {
        user = u
        session.cachedUser = u
        phase = if (u.onboarded) Phase.Ready else Phase.Onboarding
    }

    fun replaceUser(u: User) = applyUser(u)

    suspend fun loadCategories() {
        runCatching { categories = api.categories() }
    }

    fun refresh() { version++ }

    private var lastSync = android.os.SystemClock.elapsedRealtime()

    /**
     * Coming back to the app: pick up anything changed elsewhere (on the web app or by an administrator),
     * such as profile, categories, AI being switched on or off, or the account being suspended.
     */
    fun onForeground() {
        if (session.token == null || (phase != Phase.Ready && phase != Phase.Onboarding)) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastSync < 20_000) return
        lastSync = now
        viewModelScope.launch {
            try {
                val me = api.me()
                aiEnabled = me.ai; adsEnabled = me.ads
                applyUser(me.user)
                loadCategories()
                version++
            } catch (_: ApiException) { }
        }
    }

    fun toggleHideAmounts() { hideAmounts = !hideAmounts; session.hideAmounts = hideAmounts }

    private fun toSignedOut() {
        user = null; categories = emptyList(); editor = null
        phase = Phase.SignedOut
    }

    fun signOut() {
        session.clearAccount()
        BillReminders.cancel(getApplication())
        toSignedOut()
    }

    // ---------------- sign-in ----------------

    val pendingEmail: String? get() = session.pendingEmail

    private suspend fun finish(idToken: String, name: String?) {
        val (token, u) = api.exchange(idToken, name)
        session.token = token
        session.pendingRefresh = null; session.pendingEmail = null; session.pendingName = null
        loadCategories()
        runCatching { val me = api.me(); aiEnabled = me.ai; adsEnabled = me.ads }
        applyUser(u)
        version++
    }

    private suspend fun sendConfirmation(fb: FbSession, name: String?) {
        if (!api.sendVerification(fb.idToken, name)) firebase.sendVerificationEmail(fb.idToken)
    }

    private fun rememberPending(fb: FbSession, email: String, name: String?) {
        session.pendingRefresh = fb.refreshToken
        session.pendingEmail = email
        session.pendingName = name
    }

    suspend fun signUp(name: String, email: String, password: String): AuthOutcome {
        val mail = email.trim().lowercase()
        if (api.signInMethod(mail) == "google.com") throw ApiException(USE_GOOGLE)
        if (password.length < 8) throw ApiException("Use at least 8 characters for your password.")
        val fb = try { firebase.signUp(mail, password, name.trim()) } catch (e: ApiException) {
            if (e.code == "EMAIL_EXISTS" && api.signInMethod(mail) == "google.com") throw ApiException(USE_GOOGLE)
            throw e
        }
        rememberPending(fb, mail, name.trim())
        sendConfirmation(fb, name.trim())
        return AuthOutcome.NeedsVerification
    }

    suspend fun signIn(email: String, password: String): AuthOutcome {
        val mail = email.trim().lowercase()
        val fb = try { firebase.signIn(mail, password) } catch (e: ApiException) {
            if (e.code in setOf("INVALID_LOGIN_CREDENTIALS", "INVALID_PASSWORD", "EMAIL_NOT_FOUND") && api.signInMethod(mail) == "google.com") throw ApiException(USE_GOOGLE)
            throw e
        }
        if (!firebase.isEmailVerified(fb.idToken)) {
            rememberPending(fb, mail, null)
            runCatching { sendConfirmation(fb, null) }
            return AuthOutcome.NeedsVerification
        }
        finish(fb.idToken, null)
        return AuthOutcome.SignedIn
    }

    /** Returns false if the person closed the Google picker. */
    suspend fun signInWithGoogle(activity: Context): Boolean {
        val googleToken = GoogleSignIn.idToken(activity) ?: return false
        val fb = firebase.signInWithGoogle(googleToken)
        try {
            finish(fb.idToken, null)
        } catch (e: ApiException) {
            // Spendly refused it (this email signs in with a password): undo the new Google account.
            if (e.status == 409 && fb.isNewUser) firebase.delete(fb.idToken)
            throw e
        }
        return true
    }

    /** Checks whether the confirmation link has been opened; signs in if so. */
    suspend fun checkVerified(silent: Boolean = false): Boolean {
        val refresh = session.pendingRefresh ?: throw ApiException("Please sign in again.")
        val fb = firebase.refresh(refresh)
        session.pendingRefresh = fb.refreshToken
        if (!firebase.isEmailVerified(fb.idToken)) {
            if (silent) return false
            throw ApiException("We haven't seen the confirmation yet. Open the link in the email, then try again.")
        }
        finish(fb.idToken, session.pendingName)
        return true
    }

    suspend fun resendConfirmation() {
        val refresh = session.pendingRefresh ?: throw ApiException("Please sign in again.")
        val fb = firebase.refresh(refresh)
        session.pendingRefresh = fb.refreshToken
        sendConfirmation(fb, session.pendingName)
    }

    fun cancelPending() { session.pendingRefresh = null; session.pendingEmail = null; session.pendingName = null }

    suspend fun resetPassword(email: String) {
        val mail = email.trim().lowercase()
        val method = try { api.sendReset(mail) } catch (e: ApiException) {
            if (e.status == 429) throw e
            firebase.sendPasswordReset(mail); return
        }
        if (method == "google.com") throw ApiException("This email signs in with Google, so there's no password to reset. Please use Continue with Google.")
    }

    // ---------------- account ----------------

    suspend fun updateProfile(fields: JSONObject) {
        applyUser(api.updateMe(fields))
        version++
    }

    suspend fun deleteAccount() {
        api.deleteAccount()
        signOut()
    }
}
