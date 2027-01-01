package com.aqiffarooqui.muslimummah

import android.app.Activity
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Native Google sign-in bridge for the bundled web app.
 * Firebase token exchange remains in the existing JS Firebase Auth provider.
 */
class NativeGoogleAuthBridge(
    private val activity: Activity,
    private val webView: WebView
) {
    companion object {
        private const val WEB_CLIENT_ID =
            "518938483883-3f0vvd8bkcd8e0cc21h6ciifgg1j3euv.apps.googleusercontent.com"
    }

    @JavascriptInterface
    fun signInWithGoogle() {
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val token = requestGoogleIdToken()
                val quoted = JSONObject.quote(token)
                webView.post {
                    webView.evaluateJavascript(
                        "window.__onNativeGoogleSignInSuccess && window.__onNativeGoogleSignInSuccess($quoted)",
                        null
                    )
                }
            } catch (error: Throwable) {
                val code = if (error is GetCredentialCancellationException) {
                    "auth/popup-closed-by-user"
                } else {
                    "auth/native-google-sign-in-failed"
                }
                val payload = JSONObject()
                    .put("code", code)
                    .put("message", error.message ?: "Google Sign-In could not be completed.")
                val quoted = JSONObject.quote(payload.toString())
                webView.post {
                    webView.evaluateJavascript(
                        "window.__onNativeGoogleSignInError && window.__onNativeGoogleSignInError($quoted)",
                        null
                    )
                }
            }
        }
    }

    private suspend fun requestGoogleIdToken(): String {
        val manager = CredentialManager.create(activity)
        val standardOption = GetGoogleIdOption.Builder()
            .setServerClientId(WEB_CLIENT_ID)
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()

        try {
            val standardRequest = GetCredentialRequest.Builder()
                .addCredentialOption(standardOption)
                .build()
            return extractIdToken(manager.getCredential(activity, standardRequest).credential)
        } catch (cancelled: GetCredentialCancellationException) {
            // A user dismissal is final. Do not launch a second Google prompt.
            throw cancelled
        } catch (_: GetCredentialException) {
            // Retry with the explicit Google button flow only for non-cancellation
            // credential failures (for example, no eligible saved credential).
        }

        val buttonOption = GetSignInWithGoogleOption.Builder(WEB_CLIENT_ID).build()
        val buttonRequest = GetCredentialRequest.Builder()
            .addCredentialOption(buttonOption)
            .build()
        return extractIdToken(manager.getCredential(activity, buttonRequest).credential)
    }

    private fun extractIdToken(credential: Credential): String {
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            throw IllegalStateException("Google did not return a valid ID token.")
        }
        return GoogleIdTokenCredential.createFrom(credential.data).idToken
    }
}
