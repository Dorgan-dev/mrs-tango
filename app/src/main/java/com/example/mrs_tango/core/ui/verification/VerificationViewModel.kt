package com.example.mrs_tango.core.ui.verification

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mrs_tango.core.data.model.OtpPurpose
import com.example.mrs_tango.core.data.repository.EmailOtpRepository
import com.example.mrs_tango.core.utils.Result
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class OtpVerifyUiState {
    object Idle : OtpVerifyUiState()
    object Loading : OtpVerifyUiState()
    data class Verified(val otpId: String?) : OtpVerifyUiState()
    data class Error(val message: String) : OtpVerifyUiState()
}

class VerificationViewModel(
    private val repository: EmailOtpRepository = EmailOtpRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow<OtpVerifyUiState>(OtpVerifyUiState.Idle)
    val uiState: StateFlow<OtpVerifyUiState> = _uiState.asStateFlow()

    private val _cooldownSeconds = MutableStateFlow(0)
    val cooldownSeconds: StateFlow<Int> = _cooldownSeconds.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private var timerJob: Job? = null

    fun startCooldown(seconds: Int) {
        timerJob?.cancel()
        if (seconds <= 0) {
            _cooldownSeconds.value = 0
            return
        }
        timerJob = viewModelScope.launch {
            for (remaining in seconds downTo 0) {
                _cooldownSeconds.value = remaining
                if (remaining > 0) delay(1000L)
            }
        }
    }

    fun verifyOtp(email: String, purpose: OtpPurpose, otp: String) {
        viewModelScope.launch {
            _uiState.value = OtpVerifyUiState.Loading
            when (val res = repository.verifyOtp(email, purpose, otp)) {
                is Result.Success -> _uiState.value = OtpVerifyUiState.Verified(res.data.otpId)
                is Result.Error -> _uiState.value = OtpVerifyUiState.Error(res.message)
                else -> {}
            }
        }
    }

    fun resendOtp(email: String, purpose: OtpPurpose, userId: String?) {
        if (_cooldownSeconds.value > 0) return
        viewModelScope.launch {
            _uiState.value = OtpVerifyUiState.Loading
            when (val res = repository.sendOtp(email, purpose, userId)) {
                is Result.Success -> {
                    _uiState.value = OtpVerifyUiState.Idle
                    _toastMessage.emit(res.data.message.ifBlank { "Kode OTP baru telah dikirim" })
                    startCooldown(res.data.cooldownSeconds.coerceAtLeast(60))
                }
                is Result.Error -> {
                    _uiState.value = OtpVerifyUiState.Error(res.message)
                }

                else -> {}
            }
        }
    }

    fun clearError() {
        if (_uiState.value is OtpVerifyUiState.Error) {
            _uiState.value = OtpVerifyUiState.Idle
        }
    }
}