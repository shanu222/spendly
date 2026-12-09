package com.rtl.spendly.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.rtl.spendly.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest

/** A Firebase sign-in: short-lived ID token plus the refresh token that renews it. */
data class FbSession(val idToken: String, val refreshToken: String, val email: String, val isNewUser: Boolean = false)

/**
 * Firebase Authentication over its REST API, with the same project as the web app,
 * so accounts made on the web and in the app are the same accounts.
 */
class FirebaseAuth(context: Context, private val http: OkHttpClient) {
    private val key = BuildConfig.FIREBASE_API_KEY
    private val json = "application/json; charset=utf-8".toMediaType()
    private val pkg = context.packageName
    private val cert: String? = runCatching { signingSha1(context) }.getOrNull()

    private suspend fun post(url: String, body: RequestBody): JSONObject = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).post(body)
            .header("X-Android-Package", pkg)
            .apply { cert?.let { header("X-Android-Cert", it) } }
            .build()
        val res = try { http.newCall(req).execute() } catch (e: IOException) {
            throw ApiException("Can't connect right now. Check your internet connection.")
        }
        res.use {
            val obj = runCatching { JSONObject(it.body?.string().orEmpty()) }.getOrElse { JSONObject() }
            if (!it.isSuccessful) {
                val code = obj.optJSONObject("error")?.str("message").orEmpty()
                throw ApiException(message(code), it.code, code.substringBefore(" ").substringBefore(":"))
            }
            obj
        }
    }

    private suspend fun accounts(method: String, o: JSONObject) =
        post("https://identitytoolkit.googleapis.com/v1/accounts:$method?key=$key", o.toString().toRequestBody(json))

    private fun JSONObject.session(fallbackEmail: String = "") = FbSession(
        idToken = getString("idToken"), refreshToken = getString("refreshToken"),
        email = (str("email") ?: fallbackEmail).lowercase(), isNewUser = bool("isNewUser"),
    )

    suspend fun signUp(email: String, password: String, name: String): FbSession {
        val s = accounts("signUp", JSONObject().put("email", email).put("password", password).put("returnSecureToken", true)).session(email)
        if (name.isNotBlank()) runCatching { accounts("update", JSONObject().put("idToken", s.idToken).put("displayName", name).put("returnSecureToken", false)) }
        return s
    }

    suspend fun signIn(email: String, password: String): FbSession =
        accounts("signInWithPassword", JSONObject().put("email", email).put("password", password).put("returnSecureToken", true)).session(email)

    suspend fun signInWithGoogle(googleIdToken: String): FbSession = accounts(
        "signInWithIdp",
        JSONObject().put("postBody", "id_token=$googleIdToken&providerId=google.com").put("requestUri", "http://localhost")
            .put("returnIdpCredential", true).put("returnSecureToken", true),
    ).session()

    /** Fresh ID token (its claims, such as email_verified, reflect the account as it is now). */
    suspend fun refresh(refreshToken: String): FbSession {
        val r = post(
            "https://securetoken.googleapis.com/v1/token?key=$key",
            FormBody.Builder().add("grant_type", "refresh_token").add("refresh_token", refreshToken).build(),
        )
        return FbSession(r.getString("id_token"), r.getString("refresh_token"), "")
    }

    suspend fun isEmailVerified(idToken: String): Boolean =
        accounts("lookup", JSONObject().put("idToken", idToken)).optJSONArray("users")?.optJSONObject(0)?.bool("emailVerified") ?: false

    suspend fun sendVerificationEmail(idToken: String) {
        accounts("sendOobCode", JSONObject().put("requestType", "VERIFY_EMAIL").put("idToken", idToken))
    }

    suspend fun sendPasswordReset(email: String) {
        try {
            accounts("sendOobCode", JSONObject().put("requestType", "PASSWORD_RESET").put("email", email))
        } catch (e: ApiException) {
            if (e.code != "EMAIL_NOT_FOUND") throw e // don't reveal whether an account exists
        }
    }

    suspend fun delete(idToken: String) {
        runCatching { accounts("delete", JSONObject().put("idToken", idToken)) }
    }

    companion object {
        fun message(code: String): String = when {
            code.startsWith("EMAIL_EXISTS") -> "An account with this email already exists. Try signing in."
            code.startsWith("INVALID_LOGIN_CREDENTIALS") || code.startsWith("INVALID_PASSWORD") || code.startsWith("EMAIL_NOT_FOUND") -> "Email or password is incorrect."
            code.startsWith("INVALID_EMAIL") -> "Please enter a valid email address."
            code.startsWith("WEAK_PASSWORD") -> "Use at least 8 characters for your password."
            code.startsWith("TOO_MANY_ATTEMPTS") -> "Too many attempts. Please wait a few minutes and try again."
            code.startsWith("USER_DISABLED") -> "This account has been suspended. Please contact support."
            code.startsWith("TOKEN_EXPIRED") || code.startsWith("INVALID_ID_TOKEN") || code.startsWith("INVALID_REFRESH_TOKEN") -> "Your sign-in has expired. Please sign in again."
            else -> "Something went wrong. Please try again."
        }

        @Suppress("DEPRECATION")
        private fun signingSha1(context: Context): String? {
            val pm = context.packageManager
            val sig = if (Build.VERSION.SDK_INT >= 28) {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo ?: return null
                (if (info.hasMultipleSigners()) info.apkContentsSigners else info.signingCertificateHistory)?.firstOrNull()
            } else {
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures?.firstOrNull()
            } ?: return null
            return MessageDigest.getInstance("SHA-1").digest(sig.toByteArray()).joinToString("") { "%02X".format(it) }
        }
    }
}
