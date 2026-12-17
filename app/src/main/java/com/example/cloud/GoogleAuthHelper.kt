package com.example.cloud

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

sealed interface AuthAttemptResult {
    data class Success(val user: FirebaseUser) : AuthAttemptResult
    data object Cancelled : AuthAttemptResult
    data object NoSavedCredential : AuthAttemptResult
    data class Error(val message: String) : AuthAttemptResult
}

object GoogleAuthHelper {
    private val random = SecureRandom()

    private fun generateHashedNonce(): String {
        val bytes = ByteArray(32)
        random.nextBytes(bytes)
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun webClientId(context: Context): String =
        context.getString(R.string.default_web_client_id).trim()

    suspend fun attemptAutoSignIn(context: Context): AuthAttemptResult {
        val activity = context.findActivity() ?: return AuthAttemptResult.NoSavedCredential
        val clientId = webClientId(activity)
        if (clientId.isEmpty()) return AuthAttemptResult.NoSavedCredential
        return try {
            val credentialManager = CredentialManager.create(activity)
            val option = GetGoogleIdOption.Builder()
                .setServerClientId(clientId)
                .setFilterByAuthorizedAccounts(true)
                .setAutoSelectEnabled(true)
                .setNonce(generateHashedNonce())
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val response = credentialManager.getCredential(activity, request)
            exchangeGoogleCredential(response.credential)
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            AuthAttemptResult.NoSavedCredential
        } catch (_: GetCredentialCancellationException) {
            AuthAttemptResult.Cancelled
        } catch (_: GetCredentialException) {
            AuthAttemptResult.NoSavedCredential
        } catch (_: Exception) {
            AuthAttemptResult.NoSavedCredential
        }
    }

    suspend fun onGoogleSignInClicked(context: Context): AuthAttemptResult {
        val activity = context.findActivity()
            ?: return AuthAttemptResult.Error("Unable to open Google sign-in right now.")
        val clientId = webClientId(activity)
        if (clientId.isEmpty()) {
            return AuthAttemptResult.Error("Google sign-in is not configured for this build.")
        }
        return try {
            val credentialManager = CredentialManager.create(activity)
            val option = GetSignInWithGoogleOption.Builder(clientId)
                .setNonce(generateHashedNonce())
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val response = credentialManager.getCredential(activity, request)
            exchangeGoogleCredential(response.credential)
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            AuthAttemptResult.Cancelled
        } catch (e: GetCredentialException) {
            AuthAttemptResult.Error(e.errorMessage?.toString() ?: "Google sign-in could not be completed.")
        } catch (e: Exception) {
            AuthAttemptResult.Error(e.message ?: "Google sign-in failed.")
        }
    }

    private suspend fun exchangeGoogleCredential(credential: androidx.credentials.Credential): AuthAttemptResult {
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return AuthAttemptResult.Error("Unsupported sign-in credential received.")
        }
        return try {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            val authResult = Firebase.auth.signInWithCredential(firebaseCred).await()
            val user = authResult.user
                ?: return AuthAttemptResult.Error("Sign-in succeeded without a user profile.")
            AuthAttemptResult.Success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GoogleIdTokenParsingException) {
            AuthAttemptResult.Error("Could not read Google account credentials.")
        } catch (e: Exception) {
            AuthAttemptResult.Error(e.message ?: "Could not authenticate with your account.")
        }
    }

    suspend fun signOut(context: Context, onBeforeSignOut: suspend () -> Unit = {}) {
        withContext(NonCancellable) {
            runCatching { onBeforeSignOut() }
            runCatching { Firebase.auth.signOut() }
            runCatching {
                CredentialManager.create(context.applicationContext)
                    .clearCredentialState(ClearCredentialStateRequest())
            }
        }
    }
}
