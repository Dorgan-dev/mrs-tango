package com.example.mrs_tango.core.data.repository

import android.util.Log
import com.example.mrs_tango.core.data.model.OtpErrorResponse
import com.example.mrs_tango.core.data.model.OtpPurpose
import com.example.mrs_tango.core.data.model.SendOtpRequest
import com.example.mrs_tango.core.data.model.SendOtpResponse
import com.example.mrs_tango.core.data.model.VerifyOtpRequest
import com.example.mrs_tango.core.data.model.VerifyOtpResponse
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.core.utils.Result
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class EmailOtpRepository {

    companion object {
        private const val TAG = "EmailOtpRepo"
        private const val FN_SEND_OTP = "send-email-otp"
        private const val FN_VERIFY_OTP = "verify-email-otp"
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun sendOtp(
        email: String,
        purpose: OtpPurpose,
        userId: String? = null
    ): Result<SendOtpResponse> {
        return withContext(Dispatchers.IO) {
            try {
                val request = SendOtpRequest(
                    email = email.trim().lowercase(),
                    purpose = purpose.value,
                    userId = userId?.takeIf { it.isNotBlank() }
                )

                val httpResponse = SupabaseClient.client.functions.invoke(
                    function = FN_SEND_OTP,
                    body = request
                )
                val rawBody = httpResponse.bodyAsText()
                val parsed = json.decodeFromString<SendOtpResponse>(rawBody)

                if (parsed.success) {
                    Result.Success(parsed)
                } else {
                    Result.Error(parsed.message.ifBlank { "Gagal mengirim kode OTP" })
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal sendOtp ($purpose): ${e.message}", e)
                Result.Error(extractFriendlyMessage(e, "Gagal mengirim kode OTP"))
            }
        }
    }

    suspend fun verifyOtp(
        email: String,
        purpose: OtpPurpose,
        otp: String
    ): Result<VerifyOtpResponse> {
        return withContext(Dispatchers.IO) {
            try {
                val request = VerifyOtpRequest(
                    email = email.trim().lowercase(),
                    purpose = purpose.value,
                    otp = otp.trim()
                )

                val httpResponse = SupabaseClient.client.functions.invoke(
                    function = FN_VERIFY_OTP,
                    body = request
                )
                val rawBody = httpResponse.bodyAsText()
                val parsed = json.decodeFromString<VerifyOtpResponse>(rawBody)

                if (parsed.success) {
                    Result.Success(parsed)
                } else {
                    Result.Error(parsed.message.ifBlank { "Verifikasi OTP gagal" })
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal verifyOtp ($purpose): ${e.message}", e)
                Result.Error(extractFriendlyMessage(e, "Gagal memverifikasi kode OTP"))
            }
        }
    }

    private fun extractFriendlyMessage(e: Exception, fallback: String): String {
        val raw = when (e) {
            is RestException -> e.description ?: e.message
            else -> e.message
        }.orEmpty()

        val jsonStart = raw.indexOf('{')
        val jsonEnd = raw.lastIndexOf('}')
        if (jsonStart in 0 until jsonEnd) {
            val candidate = raw.substring(jsonStart, jsonEnd + 1)
            runCatching {
                val parsed = json.decodeFromString<OtpErrorResponse>(candidate)
                if (!parsed.message.isNullOrBlank()) return parsed.message
            }
        }
        return raw.ifBlank { fallback }
    }
}