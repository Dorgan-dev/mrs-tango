package com.example.mrs_tango.auth.verification

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResult
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.mrs_tango.core.base.BaseDrawerActivity
import com.example.mrs_tango.core.data.model.OtpPurpose
import com.example.mrs_tango.databinding.FragmentVerificationBinding
import kotlinx.coroutines.launch

class VerificationFragment : Fragment() {
    private var _binding: FragmentVerificationBinding? = null
    private val binding get() = _binding!!
    private val viewModel: VerificationViewModel by viewModels()
    private lateinit var email: String
    private lateinit var purpose: OtpPurpose
    private var userId: String? = null
    private var initialCooldown: Int = 60

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        email = requireArguments().getString(ARG_EMAIL).orEmpty()
        purpose = OtpPurpose.fromValue(requireArguments().getString(ARG_PURPOSE))
        userId = requireArguments().getString(ARG_USER_ID)
        initialCooldown = requireArguments().getInt(ARG_COOLDOWN, 60)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentVerificationBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val (title, buttonLabel) = when (purpose) {
            OtpPurpose.REGISTER -> "Verifikasi Pendaftaran" to "Verifikasi & Daftar"
            OtpPurpose.FORGOT_PASSWORD -> "Verifikasi Reset Password" to "Verifikasi Kode"
            OtpPurpose.DELETE_ACCOUNT -> "Konfirmasi Hapus Akun" to "Verifikasi & Hapus Akun"
        }

        (activity as? BaseDrawerActivity)?.setToolbarBackMode(title)

        binding.tvOtpTitle.text = title
        binding.tvOtpSubtitle.text = "Masukkan 6 digit kode verifikasi yang telah dikirim ke\n$email"
        binding.btnVerifyOtp.text = buttonLabel
        binding.tvBackToLogin.isVisible = activity !is BaseDrawerActivity
        binding.tvBackToLogin.setOnClickListener { parentFragmentManager.popBackStack() }

        if (savedInstanceState == null) {
            viewModel.startCooldown(initialCooldown)
        }

        binding.etOtpCode.doAfterTextChanged { text ->
            viewModel.clearError()
            val code = text?.toString().orEmpty().trim()
            binding.btnVerifyOtp.isEnabled = code.length == 6 &&
                    viewModel.uiState.value !is OtpVerifyUiState.Loading
        }

        binding.btnVerifyOtp.setOnClickListener {
            val code = binding.etOtpCode.text?.toString().orEmpty().trim()
            if (code.length != 6) {
                binding.tvOtpError.text = "Masukkan 6 digit kode OTP"
                binding.tvOtpError.isVisible = true
                return@setOnClickListener
            }
            viewModel.verifyOtp(email, purpose, code)
        }

        binding.tvResendOtp.setOnClickListener {
            viewModel.resendOtp(email, purpose, userId)
        }

        observeViewModel()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.cooldownSeconds.collect { sec ->
                        if (sec > 0) {
                            binding.tvResendOtp.text = "Kirim ulang (${sec}d)"
                            binding.tvResendOtp.isEnabled = false
                            binding.tvResendOtp.alpha = 0.5f
                        } else {
                            binding.tvResendOtp.text = "Kirim ulang kode"
                            binding.tvResendOtp.isEnabled = true
                            binding.tvResendOtp.alpha = 1.0f
                        }
                    }
                }

                launch {
                    viewModel.toastMessage.collect { msg ->
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    }
                }

                launch {
                    viewModel.uiState.collect { state ->
                        val isLoading = state is OtpVerifyUiState.Loading
                        binding.progressOtp.isVisible = isLoading
                        binding.etOtpCode.isEnabled = !isLoading
                        binding.btnVerifyOtp.isEnabled = !isLoading &&
                                binding.etOtpCode.text?.toString()?.trim()?.length == 6

                        when (state) {
                            is OtpVerifyUiState.Error -> {
                                binding.tvOtpError.text = state.message
                                binding.tvOtpError.isVisible = true
                            }
                            is OtpVerifyUiState.Verified -> {
                                binding.tvOtpError.isVisible = false
                                setFragmentResult(
                                    RESULT_KEY,
                                    bundleOf(
                                        RESULT_EMAIL to email,
                                        RESULT_PURPOSE to purpose.value,
                                        RESULT_OTP_ID to state.otpId
                                    )
                                )
                            }
                            else -> binding.tvOtpError.isVisible = false
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val RESULT_KEY = "otp_verification_result"
        const val RESULT_EMAIL = "result_email"
        const val RESULT_PURPOSE = "result_purpose"
        const val RESULT_OTP_ID = "result_otp_id"
        private const val ARG_EMAIL = "arg_email"
        private const val ARG_PURPOSE = "arg_purpose"
        private const val ARG_USER_ID = "arg_user_id"
        private const val ARG_COOLDOWN = "arg_cooldown"

        fun newInstance(
            email: String,
            purpose: OtpPurpose,
            userId: String? = null,
            cooldownSeconds: Int = 60
        ): VerificationFragment {
            return VerificationFragment().apply {
                arguments = bundleOf(
                    ARG_EMAIL to email.trim().lowercase(),
                    ARG_PURPOSE to purpose.value,
                    ARG_USER_ID to userId,
                    ARG_COOLDOWN to cooldownSeconds
                )
            }
        }
    }
}