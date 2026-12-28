package com.example.mrs_tango.core.ui.profile

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.mrs_tango.core.data.repository.AuthOtpActionRepository
import com.example.mrs_tango.core.utils.Result
import com.example.mrs_tango.databinding.BottomSheetChangePasswordBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlinx.coroutines.launch

class ChangePasswordBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetChangePasswordBinding? = null
    private val binding get() = _binding!!

    private val repo = AuthOtpActionRepository()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetChangePasswordBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val prefs = requireContext().getSharedPreferences("user_pref", Context.MODE_PRIVATE)
        val userId = prefs.getString("user_id", "").orEmpty()

        binding.btnCancelChangePass.setOnClickListener { dismiss() }

        binding.btnSaveChangePass.setOnClickListener {
            val oldPass = binding.etOldPassword.text?.toString().orEmpty()
            val newPass = binding.etNewPassword.text?.toString().orEmpty()
            val confirmPass = binding.etConfirmNewPassword.text?.toString().orEmpty()

            binding.tilOldPassword.error = null
            binding.tilNewPassword.error = null
            binding.tilConfirmNewPassword.error = null
            binding.tvChangePassError.isVisible = false

            when {
                oldPass.isBlank() -> {
                    binding.tilOldPassword.error = "Password saat ini wajib diisi"
                    return@setOnClickListener
                }
                newPass.length < 6 -> {
                    binding.tilNewPassword.error = "Password baru minimal 6 karakter"
                    return@setOnClickListener
                }
                newPass == oldPass -> {
                    binding.tilNewPassword.error = "Password baru tidak boleh sama dengan password lama"
                    return@setOnClickListener
                }
                newPass != confirmPass -> {
                    binding.tilConfirmNewPassword.error = "Konfirmasi password tidak cocok"
                    return@setOnClickListener
                }
                userId.isBlank() -> {
                    showError("Sesi login tidak ditemukan.")
                    return@setOnClickListener
                }
            }

            submitPasswordChange(userId, oldPass, newPass)
        }
    }

    private fun submitPasswordChange(userId: String, oldPass: String, newPass: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            setLoading(true)
            when (val res = repo.changePassword(userId, oldPass, newPass)) {
                is Result.Success -> {
                    setLoading(false)
                    Toast.makeText(
                        requireContext(),
                        "Password berhasil diperbarui.",
                        Toast.LENGTH_LONG
                    ).show()
                    dismiss()
                }
                is Result.Error -> {
                    setLoading(false)
                    showError(res.message)
                }
                else -> setLoading(false)
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.progressChangePass.isVisible = loading
        binding.btnSaveChangePass.isEnabled = !loading
        binding.btnCancelChangePass.isEnabled = !loading
        binding.etOldPassword.isEnabled = !loading
        binding.etNewPassword.isEnabled = !loading
        binding.etConfirmNewPassword.isEnabled = !loading
        isCancelable = !loading
    }

    private fun showError(message: String) {
        binding.tvChangePassError.text = message
        binding.tvChangePassError.isVisible = true
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}