package com.example.mrs_tango.auth.login

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.mrs_tango.R
import com.example.mrs_tango.auth.register.RegisterFragment
import com.example.mrs_tango.customer.CustomerActivity
import com.example.mrs_tango.databinding.FragmentLoginBinding
import com.example.mrs_tango.owner.OwnerActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import androidx.core.content.edit
import com.example.mrs_tango.auth.AuthActivity
import com.example.mrs_tango.cashier.CashierActivity


class LoginFragment : Fragment() {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!
    private val viewModel: LoginViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLoginBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupListeners()
        observeViewModel()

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

    private fun setupListeners() {
        // Tombol Login
        binding.btnMasuk.setOnClickListener {
            val email = binding.inputEmail.text.toString().trim()
            val password = binding.inputPassword.text.toString().trim()

            // Panggil fungsi login di ViewModel (validasi input kosong sudah ditangani di ViewModel)
            viewModel.login(email, password)
        }

        // Tombol Daftar
        binding.btnDaftar.setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.fragment_container, RegisterFragment())
                .addToBackStack(null)
                .commit()
        }

        binding.tvForgotPassword.setOnClickListener {
            (activity as? AuthActivity)?.openForgotPassword()
        }
    }

    @SuppressLint("SetTextI18n")
    private fun observeViewModel() {
        val sharedPref = requireContext()
            .getSharedPreferences("user_pref", Context.MODE_PRIVATE)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.loginState.collect { state ->
                    when (state) {
                        is LoginState.Idle -> {
                            binding.btnMasuk.isEnabled = true
                            binding.btnMasuk.text = "Masuk"
                        }

                        is LoginState.Loading -> {
                            // Ubah tampilan tombol saat proses cek ke Supabase berlangsung
                            binding.btnMasuk.isEnabled = false
                            binding.btnMasuk.text = "Memuat..."
                        }

                        is LoginState.Success -> {
                            binding.btnMasuk.isEnabled = true
                            binding.btnMasuk.text = "Masuk"

                            val user = state.user
                            val normalizedRole = user.role.trim().lowercase()

                            sharedPref.edit(commit = true) {
                                putBoolean("is_logged_in", true)
                                putString("user_id", user.id)
                                putString("name", user.name)
                                putString("user_name", user.name)
                                putString("email", user.email)
                                putString("user_email", user.email)
                                putString("role", normalizedRole)
                                putString("user_role", normalizedRole)
                                putString("auth_provider", user.authProvider)
                                putBoolean("has_password", user.hasPassword)
                            }

                            navigateByRole(state.targetDestination)
                        }

                        is LoginState.Error -> {
                            binding.btnMasuk.isEnabled = true
                            binding.btnMasuk.text = "Masuk"

                            MaterialAlertDialogBuilder(requireContext())
                                .setTitle("Login Gagal")
                                .setMessage(state.message)
                                .setPositiveButton("OK") { dialog, _ -> dialog.dismiss() }
                                .show()
                        }
                    }
                }
            }
        }
    }

    private fun navigateByRole(destination: String) {
        val targetClass = when (destination) {
            "OWNER_HOME" -> OwnerActivity::class.java
            "CASHIER_HOME" -> CashierActivity::class.java
            "CUSTOMER_HOME" -> CustomerActivity::class.java
            else -> return
        }

        val intent = Intent(requireContext(), targetClass).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        requireActivity().finish()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}