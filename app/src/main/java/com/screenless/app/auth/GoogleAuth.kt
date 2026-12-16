package com.screenless.app.auth

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.screenless.app.BuildConfig
import com.screenless.app.data.Account

/**
 * Sign in with Google through Android's Credential Manager.
 *
 * It needs a "Web application" OAuth client ID (BuildConfig.GOOGLE_WEB_CLIENT_ID) and an
 * "Android" OAuth client in the same Google Cloud project for this package and the SHA-1 in the README.
 * Without those, [configured] is false and the UI explains what is missing instead of failing.
 *
 * The returned ID token is trusted on this phone. There is no server to verify it against.
 */
object GoogleAuth {
    sealed class Outcome {
        data class Ok(val account: Account) : Outcome()
        object Cancelled : Outcome()
        data class Err(val message: String) : Outcome()
    }

    val configured: Boolean get() = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()

    suspend fun signIn(activity: Activity): Outcome {
        if (!configured) return Outcome.Err("not-configured")
        return try {
            val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
            val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
            val result = CredentialManager.create(activity).getCredential(activity, request)
            val cred = result.credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val g = GoogleIdTokenCredential.createFrom(cred.data)
                val email = g.id
                val name = g.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore('@')
                Outcome.Ok(Account(name, email, "google", System.currentTimeMillis()))
            } else {
                Outcome.Err("Google sent back something unexpected. Try email instead.")
            }
        } catch (_: GetCredentialCancellationException) {
            Outcome.Cancelled
        } catch (_: NoCredentialException) {
            Outcome.Err("No Google account on this phone was available. Add one in Settings, or use email.")
        } catch (e: GetCredentialException) {
            Outcome.Err("Google sign-in failed (${e.type.substringAfterLast('.')}). Check the client ID and SHA-1, or use email.")
        } catch (e: Exception) {
            Outcome.Err("Google sign-in failed. Try email instead.")
        }
    }
}
