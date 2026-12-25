package com.example.mrs_tango.auth.forgot

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.example.mrs_tango.auth.AuthActivity
import com.example.mrs_tango.auth.AuthFlowViewModel
import com.example.mrs_tango.core.data.repository.AuthOtpActionRepository
import com.example.mrs_tango.core.utils.Result
import com.example.mrs_tango.databinding.FragmentResetPasswordBinding
import kotlinx.coroutines.launch

class ResetPasswordFragment : Fragment() {

    private var _binding: FragmentResetPasswordBinding? = null
    private val binding get() = _binding!!

    private val authFlowViewModel: AuthFlowViewModel by activityViewModels()
    private val actionRepo = AuthOtpActionRepository()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentResetPasswordBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val targetEmail = authFlowViewModel.verifiedResetEmail
        if (targetEmail.isNullOrBlank()) {
            Toast.makeText(requireContext(), "Sesi reset password tidak valid.", Toast.LENGTH_SHORT).show()
            (activity as? AuthActivity)?.returnToLogin()
            return
        }

        binding.tvResetEmailInfo.text = "Atur password baru untuk akun $targetEmail"

        binding.btnSaveNewPassword.setOnClickListener {
            val newPass = binding.etNewPassword.text?.toString().orEmpty()
            val confirmPass = binding.etConfirmPassword.text?.toString().orEmpty()

            binding.tilNewPassword.error = null
            binding.tilConfirmPassword.error = null
            binding.tvResetError.isVisible = false

            if (newPass.length < 6) {
                binding.tilNewPassword.error = "Password minimal 6 karakter"
                return@setOnClickListener
            }
            if (newPass != confirmPass) {
                binding.tilConfirmPassword.error = "Konfirmasi password tidak cocok"
                return@setOnClickListener
            }

            submitNewPassword(targetEmail, newPass)
        }
    }

    private fun submitNewPassword(email: String, newPassword: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            setLoading(true)
            when (val res = actionRepo.updatePasswordByEmail(email, newPassword)) {
                is Result.Success -> {
                    setLoading(false)
                    authFlowViewModel.clearResetSession()
                    Toast.makeText(
                        requireContext(),
                        "Password berhasil diperbarui. Silakan login dengan password baru.",
                        Toast.LENGTH_LONG
                    ).show()
                    (activity as? AuthActivity)?.returnToLogin()
                }
                is Result.Error -> {
                    setLoading(false)
                    binding.tvResetError.text = res.message
                    binding.tvResetError.isVisible = true
                }

                else -> {}
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.progressReset.isVisible = loading
        binding.btnSaveNewPassword.isEnabled = !loading
        binding.etNewPassword.isEnabled = !loading
        binding.etConfirmPassword.isEnabled = !loading
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}