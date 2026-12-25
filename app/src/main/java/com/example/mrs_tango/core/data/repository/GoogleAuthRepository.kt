package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.GoogleAuthRequest
import com.example.mrs_tango.core.data.model.GoogleAuthResponse
import com.example.mrs_tango.core.data.model.OtpErrorResponse
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.core.utils.Result
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class GoogleAuthRepository {

    companion object {
        private const val TAG = "GoogleAuthRepo"
        private const val FN_GOOGLE_AUTH = "google-auth"
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun authenticateWithIdToken(idToken: String): Result<GoogleAuthResponse> {
        return withContext(Dispatchers.IO) {
            try {
                val httpResponse = SupabaseClient.client.functions.invoke(
                    function = FN_GOOGLE_AUTH,
                    body = GoogleAuthRequest(idToken = idToken)
                )
                val rawBody = httpResponse.bodyAsText()
                val parsed = json.decodeFromString<GoogleAuthResponse>(rawBody)

                if (parsed.success && parsed.user != null) {
                    Result.Success(parsed)
                } else {
                    Result.Error(parsed.message.ifBlank { "Autentikasi Google gagal." })
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal authenticateWithIdToken: ${e.message}", e)
                Result.Error(extractFriendlyMessage(e))
            }
        }
    }

    private fun extractFriendlyMessage(e: Exception): String {
        val raw = when (e) {
            is RestException -> e.description ?: e.message
            else -> e.message
        }.orEmpty()

        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start in 0 until end) {
            runCatching {
                val err = json.decodeFromString<OtpErrorResponse>(raw.substring(start, end + 1))
                if (!err.message.isNullOrBlank()) return err.message
            }
        }
        return raw.ifBlank { "Terjadi kesalahan saat masuk dengan Google." }
    }
}