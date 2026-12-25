package com.example.mrs_tango.core.auth

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.mrs_tango.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import java.security.MessageDigest
import java.util.UUID

sealed class GoogleTokenResult {
    data class Success(val idToken: String) : GoogleTokenResult()
    object Cancelled : GoogleTokenResult()
    data class Error(val message: String) : GoogleTokenResult()
}

class GoogleSignInHelper(private val context: Context) {

    companion object {
        private const val TAG = "GoogleSignInHelper"
    }

    private val credentialManager = CredentialManager.create(context)
    suspend fun requestIdToken(activityContext: Context): GoogleTokenResult {
        val webClientId = context.getString(R.string.google_web_client_id).trim()
        if (webClientId.isEmpty() || webClientId.startsWith("PASTE_")) {
            return GoogleTokenResult.Error("Google Web Client ID belum dikonfigurasi.")
        }

        val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId)
            .setNonce(createHashedNonce())
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInWithGoogleOption)
            .build()

        return try {
            val response = credentialManager.getCredential(
                context = activityContext,
                request = request
            )
            val credential = response.credential
            Log.d(TAG, "Credential diterima: type=${credential.type}")

            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val parsed = GoogleIdTokenCredential.createFrom(credential.data)
                Log.d(TAG, "ID Token berhasil diambil untuk: ${parsed.id}")
                GoogleTokenResult.Success(parsed.idToken)
            } else {
                GoogleTokenResult.Error("Tipe kredensial Google tidak dikenali: ${credential.type}")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Cancelled: type=${e.type}, msg=${e.errorMessage}", e)
            // Jika Play Services membawa pesan error teknis (bukan user tekan back), tampilkan
            val msg = e.errorMessage?.toString().orEmpty()
            if (msg.contains("reauth", ignoreCase = true) ||
                msg.contains("developer", ignoreCase = true) ||
                msg.contains("28436") ||
                msg.contains("16:")
            ) {
                GoogleTokenResult.Error("Google Sign-In ditolak sistem: $msg")
            } else {
                GoogleTokenResult.Cancelled
            }
        } catch (e: NoCredentialException) {
            Log.e(TAG, "NoCredential: ${e.errorMessage}", e)
            GoogleTokenResult.Error("Tidak ada akun Google tersedia: ${e.errorMessage ?: "cek Play Services"}")
        } catch (e: GoogleIdTokenParsingException) {
            Log.e(TAG, "Gagal parse token Google", e)
            GoogleTokenResult.Error("Gagal membaca data token Google.")
        } catch (e: GetCredentialException) {
            Log.e(TAG, "GetCredentialException: type=${e.type}, msg=${e.errorMessage}", e)
            GoogleTokenResult.Error("Gagal autentikasi Google: ${e.errorMessage ?: e.message}")
        }
    }

    /** Dipanggil saat logout agar pemilihan akun tidak nyangkut di akun lama */
    suspend fun clearSession() {
        runCatching {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        }
    }

    private fun createHashedNonce(): String {
        val raw = UUID.randomUUID().toString()
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}