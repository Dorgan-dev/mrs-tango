package com.example.mrs_tango.auth

import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import com.example.mrs_tango.core.utils.Result
import com.example.mrs_tango.auth.login.LoginFragment
import com.example.mrs_tango.auth.forgot.ForgotPasswordFragment
import com.example.mrs_tango.auth.forgot.ResetPasswordFragment
import com.example.mrs_tango.core.data.model.OtpPurpose
import com.example.mrs_tango.core.data.repository.AuthOtpActionRepository
import com.example.mrs_tango.auth.verification.VerificationFragment
import com.example.mrs_tango.databinding.ActivityAuthBinding
import kotlinx.coroutines.launch


class AuthActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAuthBinding
    private val authFlowViewModel: AuthFlowViewModel by viewModels()
    private val otpActionRepo = AuthOtpActionRepository()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setupOtpResultListener()

        // Menampilkan LoginFragment sebagai fragment utama
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(binding.fragmentContainer.id, LoginFragment())
                .commit()
        }
    }

    private fun setupOtpResultListener() {
        supportFragmentManager.setFragmentResultListener(
            VerificationFragment.RESULT_KEY,
            this
        ) { _, bundle ->
            val email = bundle.getString(VerificationFragment.RESULT_EMAIL).orEmpty()
            val purpose = bundle.getString(VerificationFragment.RESULT_PURPOSE)
            val otpId = bundle.getString(VerificationFragment.RESULT_OTP_ID)

            when (purpose) {
                OtpPurpose.REGISTER.value -> finalizeVerifiedRegistration()
                OtpPurpose.FORGOT_PASSWORD.value -> {
                    authFlowViewModel.saveVerifiedResetSession(email, otpId)
                    openResetPassword()
                }
            }
        }
    }

    fun openForgotPassword() {
        supportFragmentManager.beginTransaction()
            .replace(binding.fragmentContainer.id, ForgotPasswordFragment())
            .addToBackStack("ForgotPassword")
            .commit()
    }

    fun openOtpVerification(
        email: String,
        purpose: OtpPurpose,
        cooldownSeconds: Int = 60
    ) {
        val fragment = VerificationFragment.newInstance(
            email = email,
            purpose = purpose,
            cooldownSeconds = cooldownSeconds
        )
        supportFragmentManager.beginTransaction()
            .replace(binding.fragmentContainer.id, fragment)
            .addToBackStack("OtpAuth")
            .commit()
    }

    private fun openResetPassword() {
        supportFragmentManager.beginTransaction()
            .replace(binding.fragmentContainer.id, ResetPasswordFragment())
            .addToBackStack("ResetPassword")
            .commit()
    }

    fun returnToLogin() {
        supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
    }

    private fun finalizeVerifiedRegistration() {
        val pending = authFlowViewModel.pendingRegistration
        if (pending == null) {
            Toast.makeText(this, "Data pendaftaran tidak ditemukan. Silakan ulangi.", Toast.LENGTH_LONG).show()
            returnToLogin()
            return
        }

        lifecycleScope.launch {
            when (val res = otpActionRepo.completeVerifiedRegistration(pending)) {
                is Result.Success -> {
                    authFlowViewModel.clearPendingRegistration()
                    Toast.makeText(
                        this@AuthActivity,
                        "Pendaftaran berhasil! Silakan login dengan akun Anda.",
                        Toast.LENGTH_LONG
                    ).show()
                    returnToLogin()
                }
                is Result.Error -> {
                    Toast.makeText(this@AuthActivity, res.message, Toast.LENGTH_LONG).show()
                }

                else -> {}
            }
        }
    }
}
