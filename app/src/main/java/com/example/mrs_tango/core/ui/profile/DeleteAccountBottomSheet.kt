package com.example.mrs_tango.core.ui.profile

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.mrs_tango.core.data.model.OtpPurpose
import com.example.mrs_tango.core.data.repository.AccountDeletionRepository
import com.example.mrs_tango.core.data.repository.EmailOtpRepository
import com.example.mrs_tango.core.utils.Result
import com.example.mrs_tango.databinding.BottomSheetDeleteAccountBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlinx.coroutines.launch

class DeleteAccountBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetDeleteAccountBinding? = null
    private val binding get() = _binding!!

    private val deletionRepo = AccountDeletionRepository()
    private val otpRepo = EmailOtpRepository()

    /** Dipanggil setelah password benar & OTP berhasil dikirim via email */
    var onOtpSent: ((email: String, userId: String, cooldownSeconds: Int) -> Unit)? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetDeleteAccountBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val prefs = requireContext().getSharedPreferences("user_pref", Context.MODE_PRIVATE)
        val userId = prefs.getString("user_id", "").orEmpty()
        val email = prefs.getString("user_email", "").orEmpty()

        binding.tvDeleteTargetEmail.text =
            "Kode verifikasi akan dikirim ke email: $email"

        binding.btnCancelDelete.setOnClickListener { dismiss() }

        binding.btnContinueDelete.setOnClickListener {
            val password = binding.etDeletePassword.text?.toString().orEmpty()
            if (password.isBlank()) {
                binding.tilDeletePassword.error = "Password wajib diisi"
                return@setOnClickListener
            }
            binding.tilDeletePassword.error = null
            binding.tvDeleteError.isVisible = false

            if (userId.isBlank()) {
                showError("Sesi login tidak ditemukan.")
                return@setOnClickListener
            }

            validateAndSendOtp(userId, password)
        }
    }

    private fun validateAndSendOtp(userId: String, password: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            setLoading(true)

            when (val checkRes = deletionRepo.validateBeforeDelete(userId, password)) {
                is Result.Error -> {
                    setLoading(false)
                    showError(checkRes.message)
                }
                is Result.Success -> {
                    val verifiedEmail = checkRes.data
                    when (val otpRes = otpRepo.sendOtp(verifiedEmail, OtpPurpose.DELETE_ACCOUNT, userId)) {
                        is Result.Success -> {
                            setLoading(false)
                            val cooldown = otpRes.data.cooldownSeconds.coerceAtLeast(60)
                            dismiss()
                            onOtpSent?.invoke(verifiedEmail, userId, cooldown)
                        }
                        is Result.Error -> {
                            setLoading(false)
                            showError(otpRes.message)
                        }

                        else -> {}
                    }
                }

                else -> {}
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.progressDelete.isVisible = loading
        binding.btnContinueDelete.isEnabled = !loading
        binding.btnCancelDelete.isEnabled = !loading
        binding.etDeletePassword.isEnabled = !loading
        isCancelable = !loading
    }

    private fun showError(message: String) {
        binding.tvDeleteError.text = message
        binding.tvDeleteError.isVisible = true
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}