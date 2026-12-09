package com.rtl.spendly.data

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.rtl.spendly.BuildConfig

object GoogleSignIn {
    /** Shows Android's Google account picker. Returns a Google ID token, or null if the person closed it. */
    suspend fun idToken(activity: Context): String? {
        val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val cred = CredentialManager.create(activity).getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                GoogleIdTokenCredential.createFrom(cred.data).idToken
            } else throw ApiException("Google sign-in didn't complete. Please try again.")
        } catch (e: GetCredentialCancellationException) {
            null
        } catch (e: NoCredentialException) {
            throw ApiException("Add a Google account to this phone in Settings, then try again.")
        } catch (e: GetCredentialException) {
            throw ApiException("Google sign-in isn't available right now. Please try again or use your email.")
        }
    }
}
