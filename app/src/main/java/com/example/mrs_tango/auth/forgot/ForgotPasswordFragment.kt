package com.example.mrs_tango.auth.forgot

import android.os.Bundle
import android.util.Patterns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.mrs_tango.auth.AuthActivity
import com.example.mrs_tango.core.data.model.OtpPurpose
import com.example.mrs_tango.core.data.repository.EmailOtpRepository
import com.example.mrs_tango.core.utils.Result
import com.example.mrs_tango.databinding.FragmentForgotPasswordBinding
import kotlinx.coroutines.launch

class ForgotPasswordFragment : Fragment() {

    private var _binding: FragmentForgotPasswordBinding? = null
    private val binding get() = _binding!!

    private val otpRepo = EmailOtpRepository()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentForgotPasswordBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.tvBackToLogin.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        binding.btnSendForgotOtp.setOnClickListener {
            val email = binding.etForgotEmail.text?.toString().orEmpty().trim().lowercase()
            if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                binding.tilForgotEmail.error = "Masukkan format email yang valid"
                return@setOnClickListener
            }
            binding.tilForgotEmail.error = null
            binding.tvForgotError.isVisible = false

            sendResetOtp(email)
        }
    }

    private fun sendResetOtp(email: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            setLoading(true)
            when (val res = otpRepo.sendOtp(email, OtpPurpose.FORGOT_PASSWORD)) {
                is Result.Success -> {
                    setLoading(false)
                    val cooldown = res.data.cooldownSeconds.coerceAtLeast(60)
                    (activity as? AuthActivity)?.openOtpVerification(
                        email = email,
                        purpose = OtpPurpose.FORGOT_PASSWORD,
                        cooldownSeconds = cooldown
                    )
                }
                is Result.Error -> {
                    setLoading(false)
                    binding.tvForgotError.text = res.message
                    binding.tvForgotError.isVisible = true
                }

                else -> {}
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.progressForgot.isVisible = loading
        binding.btnSendForgotOtp.isEnabled = !loading
        binding.etForgotEmail.isEnabled = !loading
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}