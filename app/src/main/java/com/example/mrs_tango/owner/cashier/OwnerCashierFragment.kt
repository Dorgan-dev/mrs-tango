package com.example.mrs_tango.owner.cashier

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.mrs_tango.core.data.model.UserProfileModel
import com.example.mrs_tango.databinding.FragmentOwnerCashierBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class OwnerCashierFragment : Fragment() {
    private var _binding: FragmentOwnerCashierBinding? = null
    private val binding get() = _binding!!
    private val viewModel: OwnerCashierViewModel by viewModels()
    private lateinit var adapter: OwnerCashierAdapter

    // Menginflasi layout binding dan mengembalikan root view fragment.
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOwnerCashierBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Menginisialisasi adapter, RecyclerView, aksi tambah/edit kasir, lalu memuat data pengguna.
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = OwnerCashierAdapter(
            onToggleActive = { user, active -> viewModel.toggleUserActive(user, active) },
            onEditClick = { user ->
                OwnerCashierFormFragment(existingUser = user) { updated ->
                    viewModel.saveCashier(
                        existingId = user.id,
                        name = updated.name.orEmpty(),
                        email = updated.email.orEmpty(),
                        phone = updated.phone,
                        password = updated.password,
                        isActive = updated.isActiveBool
                    )
                }.show(parentFragmentManager, "EditCashier")
            },
            onDeleteClick = { user ->
                showDeleteCashierDialog(user)
            }
        )

        binding.rvCashier.layoutManager = LinearLayoutManager(requireContext())
        binding.rvCashier.adapter = adapter

        binding.chipRoleAll.visibility = View.GONE
        binding.chipRoleCashier.visibility = View.GONE
        binding.chipRoleCustomer.visibility = View.GONE
        binding.chipRoleOwner.visibility = View.GONE

        binding.fabAddCashier.setOnClickListener {
            OwnerCashierFormFragment(existingUser = null) { newUser ->
                viewModel.saveCashier(
                    existingId = null,
                    name = newUser.name.orEmpty(),
                    email = newUser.email.orEmpty(),
                    phone = newUser.phone,
                    password = newUser.password,
                    isActive = newUser.isActiveBool
                )
            }.show(parentFragmentManager, "AddCashier")
        }

        observeViewModel()
        viewModel.loadUsers()
    }

    // Mengamati perubahan status data dan aksi dari ViewModel untuk memperbarui UI dan menampilkan notifikasi.
    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.dataState.collect { state ->
                        when (state) {
                            is OwnerCashierDataState.Loading -> binding.progressBar.visibility = View.VISIBLE
                            is OwnerCashierDataState.Success -> {
                                binding.progressBar.visibility = View.GONE
                                adapter.submitList(state.users)
                            }
                            is OwnerCashierDataState.Error -> binding.progressBar.visibility = View.GONE
                        }
                    }
                }

                launch {
                    viewModel.actionState.collect { state ->
                        when (state) {
                            is OwnerCashierActionState.Success -> {
                                Toast.makeText(requireContext(), state.message, Toast.LENGTH_SHORT).show()
                            }
                            is OwnerCashierActionState.Error -> {
                                Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                            }
                            OwnerCashierActionState.Idle -> Unit
                        }
                    }
                }
            }
        }
    }

    private fun showDeleteCashierDialog(user: UserProfileModel) {
        val label = user.name?.ifBlank { null } ?: user.email
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Hapus Akun Kasir?")
            .setMessage(
                "Akun \"$label\" akan dihapus dan tidak dapat login lagi.\n\n" +
                        "Riwayat booking, sesi bermain, dan transaksi yang pernah ditangani kasir ini tetap tersimpan aman."
            )
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                viewModel.deleteCashier(user)
            }
            .show()
    }

    // Membersihkan referensi view binding untuk mencegah memory leak saat view dihancurkan.
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}