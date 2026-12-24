package com.example.mrs_tango.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class OtpPurpose(val value: String) {
    REGISTER("register"),
    FORGOT_PASSWORD("forgot_password"),
    DELETE_ACCOUNT("delete_account");

    companion object {
        fun fromValue(raw: String?): OtpPurpose {
            return entries.firstOrNull { it.value == raw } ?: REGISTER
        }
    }
}

@Serializable
data class SendOtpRequest(
    val email: String,
    val purpose: String,
    @SerialName("user_id")
    val userId: String? = null
)

@Serializable
data class SendOtpResponse(
    val success: Boolean = false,
    val message: String = "",
    @SerialName("expires_in_seconds")
    val expiresInSeconds: Int = 600,
    @SerialName("cooldown_seconds")
    val cooldownSeconds: Int = 60,
    @SerialName("retry_after_seconds")
    val retryAfterSeconds: Int? = null
)

@Serializable
data class VerifyOtpRequest(
    val email: String,
    val purpose: String,
    val otp: String
)

@Serializable
data class VerifyOtpResponse(
    val success: Boolean = false,
    val message: String = "",
    @SerialName("otp_id")
    val otpId: String? = null
)

@Serializable
data class OtpErrorResponse(
    val success: Boolean = false,
    val message: String? = null,
    @SerialName("retry_after_seconds")
    val retryAfterSeconds: Int? = null
)