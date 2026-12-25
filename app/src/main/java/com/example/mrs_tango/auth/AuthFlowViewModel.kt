package com.example.mrs_tango.auth

import androidx.lifecycle.ViewModel

data class PendingRegistration(
    val name: String,
    val email: String,
    val gender: String,
    val birthDate: String,
    val password: String
)

class AuthFlowViewModel : ViewModel() {

    var pendingRegistration: PendingRegistration? = null
        private set

    var verifiedResetEmail: String? = null
        private set

    var verifiedResetOtpId: String? = null
        private set

    fun savePendingRegistration(data: PendingRegistration) {
        pendingRegistration = data
    }

    fun clearPendingRegistration() {
        pendingRegistration = null
    }

    fun saveVerifiedResetSession(email: String, otpId: String?) {
        verifiedResetEmail = email.trim().lowercase()
        verifiedResetOtpId = otpId
    }

    fun clearResetSession() {
        verifiedResetEmail = null
        verifiedResetOtpId = null
    }
}