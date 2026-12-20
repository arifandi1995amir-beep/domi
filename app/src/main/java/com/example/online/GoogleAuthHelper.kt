package com.example.online

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

sealed interface GoogleAuthResult {
    data class Success(val user: FirebaseUser) : GoogleAuthResult
    data object Cancelled : GoogleAuthResult
    data object NoCredential : GoogleAuthResult
    data class Error(val message: String) : GoogleAuthResult
}

object GoogleAuthHelper {

    suspend fun attemptAutoSignIn(context: Context): FirebaseUser? {
        Firebase.auth.currentUser?.let { return it }
        val activity = context.findActivity() ?: return null
        val clientId = context.getString(R.string.default_web_client_id)
        if (clientId.isBlank()) return null

        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        return try {
            val response = CredentialManager.create(activity).getCredential(activity, request)
            val cred = response.credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val firebaseCred = GoogleAuthProvider.getCredential(idToken, null)
                Firebase.auth.signInWithCredential(firebaseCred).await().user
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            null
        } catch (_: GetCredentialCancellationException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun signInInteractive(context: Context): GoogleAuthResult {
        val activity = context.findActivity()
            ?: return GoogleAuthResult.Error("Jendela aplikasi tidak siap untuk masuk dengan Google.")
        val clientId = context.getString(R.string.default_web_client_id)
        if (clientId.isBlank()) {
            return GoogleAuthResult.Error("Konfigurasi Google Sign-In belum lengkap.")
        }

        val option = GetSignInWithGoogleOption.Builder(clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        return try {
            val response = CredentialManager.create(activity).getCredential(activity, request)
            val cred = response.credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val firebaseCred = GoogleAuthProvider.getCredential(idToken, null)
                val user = Firebase.auth.signInWithCredential(firebaseCred).await().user
                if (user != null) {
                    GoogleAuthResult.Success(user)
                } else {
                    GoogleAuthResult.Error("Gagal memuat akun Google. Silakan coba lagi.")
                }
            } else {
                GoogleAuthResult.Error("Kredensial Google tidak dikenali.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            GoogleAuthResult.Cancelled
        } catch (_: NoCredentialException) {
            GoogleAuthResult.NoCredential
        } catch (_: Exception) {
            GoogleAuthResult.Error("Gagal menghubungkan akun Google. Silakan periksa koneksi lalu coba lagi.")
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable + Dispatchers.IO) {
            Firebase.auth.signOut()
            runCatching {
                CredentialManager.create(context.applicationContext)
                    .clearCredentialState(ClearCredentialStateRequest())
            }
        }
    }

    fun safeDisplayName(user: FirebaseUser?): String {
        val raw = user?.displayName?.trim().orEmpty()
        if (raw.isNotEmpty()) return raw.take(20)
        return "Pemain"
    }
}
