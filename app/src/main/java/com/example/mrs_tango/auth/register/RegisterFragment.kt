package com.example.mrs_tango.auth.register

import android.os.Bundle
import android.util.Patterns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.example.mrs_tango.R
import com.example.mrs_tango.auth.AuthActivity
import com.example.mrs_tango.auth.AuthFlowViewModel
import com.example.mrs_tango.auth.PendingRegistration
import com.example.mrs_tango.auth.login.LoginFragment
import com.example.mrs_tango.core.data.model.OtpPurpose
import com.example.mrs_tango.core.data.repository.EmailOtpRepository
import com.example.mrs_tango.core.utils.Result
import com.example.mrs_tango.databinding.FragmentRegisterBinding
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class RegisterFragment : Fragment() {

    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!

    private val authFlowViewModel: AuthFlowViewModel by activityViewModels()
    private val otpRepo = EmailOtpRepository()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRegisterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // 1. Tampilkan Date Picker
        binding.inputBirthDate.setOnClickListener {
            val datePicker = MaterialDatePicker.Builder.datePicker()
                .setTitleText("Pilih Tanggal Lahir")
                .build()

            datePicker.addOnPositiveButtonClickListener { selection ->
                val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                binding.inputBirthDate.setText(formatter.format(Date(selection)))
            }
            datePicker.show(parentFragmentManager, "DATE_PICKER")
        }

        // 2. Tombol Daftar -> validasi lalu kirim OTP sebelum INSERT ke DB
        binding.btnDaftar.setOnClickListener {
            val name = binding.inputName.text.toString().trim()
            val email = binding.inputEmail.text.toString().trim()
            val birthDate = binding.inputBirthDate.text.toString().trim()
            val password = binding.inputPassword.text.toString().trim()
            val confirmPassword = binding.inputConfirmPassword.text.toString().trim()
            val gender = getSelectedGender()

            val validationError = validateInputs(
                name = name,
                email = email,
                gender = gender,
                birthDate = birthDate,
                password = password,
                confirmPassword = confirmPassword
            )
            if (validationError != null) {
                showWarningDialog(validationError)
                return@setOnClickListener
            }

            startRegistrationWithOtp(
                name = name,
                email = email,
                gender = gender,
                birthDate = birthDate,
                password = password
            )
        }

        // 3. Sudah punya akun? Login
        binding.btnMasuk.setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.fragment_container, LoginFragment())
                .addToBackStack(null)
                .commit()
        }

        binding.btnGoogle.setOnClickListener {
            (activity as? AuthActivity)?.startGoogleSignIn(
                onLoadingChanged = { loading ->
                    binding.btnGoogle.isEnabled = !loading
                    binding.btnGoogle.text =
                        if (loading) "Memuat..." else "Google"
                },
                onError = { message ->
                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Autentikasi Google")
                        .setMessage(message)
                        .setPositiveButton("OK", null)
                        .show()
                }
            )
        }
    }

    private fun validateInputs(
        name: String,
        email: String,
        gender: String,
        birthDate: String,
        password: String,
        confirmPassword: String
    ): String? {
        return when {
            name.isEmpty() -> "Nama lengkap wajib diisi."
            email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches() ->
                "Format email tidak valid."
            gender.isEmpty() -> "Pilih jenis kelamin terlebih dahulu."
            birthDate.isEmpty() -> "Tanggal lahir wajib diisi."
            password.length < 6 -> "Password minimal 6 karakter."
            password != confirmPassword -> "Konfirmasi password tidak cocok."
            else -> null
        }
    }

    private fun startRegistrationWithOtp(
        name: String,
        email: String,
        gender: String,
        birthDate: String,
        password: String
    ) {
        val normalizedEmail = email.trim().lowercase()

        viewLifecycleOwner.lifecycleScope.launch {
            setRegisterLoading(true)
            when (val res = otpRepo.sendOtp(normalizedEmail, OtpPurpose.REGISTER)) {
                is Result.Success -> {
                    setRegisterLoading(false)
                    // Simpan data form sementara di Activity, BELUM di-INSERT ke mobile.users
                    authFlowViewModel.savePendingRegistration(
                        PendingRegistration(
                            name = name.trim(),
                            email = normalizedEmail,
                            gender = gender,
                            birthDate = birthDate,
                            password = password
                        )
                    )
                    val cooldown = res.data.cooldownSeconds.coerceAtLeast(60)
                    (activity as? AuthActivity)?.openOtpVerification(
                        email = normalizedEmail,
                        purpose = OtpPurpose.REGISTER,
                        cooldownSeconds = cooldown
                    )
                }
                is Result.Error -> {
                    setRegisterLoading(false)
                    showWarningDialog(res.message)
                }

                else -> {}
            }
        }
    }

    private fun setRegisterLoading(loading: Boolean) {
        binding.btnDaftar.isEnabled = !loading
        binding.btnDaftar.text = if (loading) "Mengirim OTP..." else "Daftar"
        binding.btnMasuk.isEnabled = !loading
    }

    private fun showWarningDialog(message: String) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Peringatan")
            .setMessage(message)
            .setPositiveButton("OK") { d, _ -> d.dismiss() }
            .show()
    }

    private fun getSelectedGender(): String {
        return when (binding.chipGroupGender.checkedChipId) {
            R.id.chipMale -> "Laki-laki"
            R.id.chipFemale -> "Perempuan"
            else -> ""
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}