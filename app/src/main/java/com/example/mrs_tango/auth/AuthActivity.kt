package com.example.mrs_tango.auth

import android.content.Intent
import android.os.Bundle
import android.util.Log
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
import com.example.mrs_tango.cashier.CashierActivity
import com.example.mrs_tango.core.auth.GoogleSignInHelper
import com.example.mrs_tango.core.auth.GoogleTokenResult
import com.example.mrs_tango.core.data.model.GoogleAuthUserDto
import com.example.mrs_tango.core.data.repository.GoogleAuthRepository
import com.example.mrs_tango.customer.CustomerActivity
import com.example.mrs_tango.databinding.ActivityAuthBinding
import com.example.mrs_tango.owner.OwnerActivity
import kotlinx.coroutines.launch


class AuthActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAuthBinding
    private val authFlowViewModel: AuthFlowViewModel by viewModels()
    private val otpActionRepo = AuthOtpActionRepository()
    private val googleAuthRepo = GoogleAuthRepository()
    private val googleSignInHelper by lazy { GoogleSignInHelper(this) }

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

    fun startGoogleSignIn(
        onLoadingChanged: (Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        Log.d("GoogleAuthFlow", "1. Mulai Google Sign-In")
        lifecycleScope.launch {
            onLoadingChanged(true)

            when (val tokenRes = googleSignInHelper.requestIdToken(this@AuthActivity)) {
                is GoogleTokenResult.Cancelled -> {
                    Log.w("GoogleAuthFlow", "2. Dibatalkan (Cancelled)")
                    onLoadingChanged(false)
                }
                is GoogleTokenResult.Error -> {
                    Log.e("GoogleAuthFlow", "2. Error ambil token: ${tokenRes.message}")
                    onLoadingChanged(false)
                    onError(tokenRes.message)
                }
                is GoogleTokenResult.Success -> {
                    Log.d("GoogleAuthFlow", "2. ID Token didapat (panjang=${tokenRes.idToken.length}), kirim ke Edge Function...")
                    when (val authRes = googleAuthRepo.authenticateWithIdToken(tokenRes.idToken)) {
                        is Result.Success -> {
                            val data = authRes.data
                            val user = data.user
                            Log.d("GoogleAuthFlow", "3. Edge Function sukses: role=${user?.role}, email=${user?.email}")
                            if (user == null) {
                                onLoadingChanged(false)
                                onError("Data user kosong dari server.")
                                return@launch
                            }
                            saveSessionAndNavigate(user, data.message)
                        }
                        is Result.Error -> {
                            Log.e("GoogleAuthFlow", "3. Edge Function error: ${authRes.message}")
                            onLoadingChanged(false)
                            onError(authRes.message)
                        }

                        else -> {}
                    }
                }
            }
        }
    }

    private fun saveSessionAndNavigate(user: GoogleAuthUserDto, message: String) {
        val normalizedRole = user.role.trim().lowercase()

        getSharedPreferences("user_pref", MODE_PRIVATE).edit().apply {
            putBoolean("is_logged_in", true) // samakan jika login manual pakai flag ini
            putString("user_id", user.id)
            putString("user_name", user.name)
            putString("user_email", user.email)
            putString("user_role", normalizedRole)
            putString("role", normalizedRole) // cadangan jika ada screen yang baca key "role"
            putString("auth_provider", user.authProvider)
            putBoolean("has_password", user.hasPassword)
            commit() // gunakan commit() agar data pasti tertulis sebelum startActivity
        }

        Log.d("GoogleAuthFlow", "4. Pindah ke Activity untuk role=$normalizedRole")
        Toast.makeText(this, message.ifBlank { "Berhasil masuk." }, Toast.LENGTH_SHORT).show()

        val targetActivity = when (normalizedRole) {
            "owner" -> OwnerActivity::class.java
            "cashier", "kasir" -> CashierActivity::class.java
            else -> CustomerActivity::class.java
        }

        val intent = Intent(this, targetActivity).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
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
