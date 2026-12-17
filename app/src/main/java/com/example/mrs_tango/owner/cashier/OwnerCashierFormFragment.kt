package com.example.mrs_tango.owner.cashier

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.example.mrs_tango.core.data.model.UserProfileModel
import com.example.mrs_tango.databinding.FragmentOwnerCashierFormBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class OwnerCashierFormFragment(
    private val existingUser: UserProfileModel? = null,
    private val onSubmit: (UserProfileModel) -> Unit
) : BottomSheetDialogFragment() {
    private var _binding: FragmentOwnerCashierFormBinding? = null
    private val binding get() = _binding!!

    // Menginflasi layout binding dan mengembalikan root view bottom sheet.
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOwnerCashierFormBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Mengisi awal form dan memasang aksi simpan saat tombol ditekan.
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        populateForm()

        binding.btnSaveCashier.setOnClickListener {
            val userModel = buildValidatedUser() ?: return@setOnClickListener
            onSubmit(userModel)
            dismiss()
        }
    }

    // Mengisi field form berdasarkan mode edit data pengguna atau tambah kasir baru.
    private fun populateForm() = with(binding) {
        if (existingUser != null) {
            tvFormTitle.text = "Edit Data Pengguna"
            etName.setText(existingUser.name)
            etEmail.setText(existingUser.email)
            etEmail.isEnabled = false
            etPhone.setText(existingUser.phone.orEmpty())
            tilPassword.hint = "Password Baru (Kosongkan jika tetap)"
            switchCashierActive.isChecked = existingUser.isActive == 1
        } else {
            tvFormTitle.text = "Tambah Kasir"
            tilPassword.hint = "Password Login (Opsional)"
            switchCashierActive.isChecked = true
        }
    }

    // Memvalidasi input wajib lalu membuat objek UserProfileModel atau mengembalikan null jika tidak valid.
    private fun buildValidatedUser(): UserProfileModel? = with(binding) {
        val name = etName.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val phone = etPhone.text.toString().trim()
        val password = etPassword.text.toString().trim().ifEmpty { null }

        if (name.isEmpty()) {
            etName.error = "Nama lengkap wajib diisi"
            return null
        }

        if (existingUser == null && email.isEmpty()) {
            etEmail.error = "Email wajib diisi"
            return null
        }

        UserProfileModel(
            id = existingUser?.id.orEmpty(),
            name = name,
            email = existingUser?.email ?: email,
            phone = phone.ifEmpty { null },
            role = existingUser?.role ?: "cashier",
            password = password,
            isActive = if (switchCashierActive.isChecked) 1 else 0
        )
    }

    // Membersihkan referensi view binding untuk mencegah memory leak saat view dihancurkan.
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}