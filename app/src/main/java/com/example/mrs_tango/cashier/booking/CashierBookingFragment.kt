package com.example.mrs_tango.cashier.booking

import android.content.Context
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import coil.load
import com.example.mrs_tango.core.data.model.CashierBookingItem
import com.example.mrs_tango.databinding.FragmentCashierBookingBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class CashierBookingFragment : Fragment() {

    private var _binding: FragmentCashierBookingBinding? = null
    private val binding get() = _binding!!

    private val viewModel: CashierBookingViewModel by viewModels()
    private lateinit var adapter: CashierBookingAdapter
    private var currentCashierId: String = ""

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCashierBookingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        currentCashierId = requireContext()
            .getSharedPreferences("user_pref", Context.MODE_PRIVATE)
            .getString("user_id", "") ?: ""

        adapter = CashierBookingAdapter(
            onViewProof = { url -> showProofDialog(url) },
            onConfirm = { item -> showConfirmDialog(item) },
            onReject = { item -> showRejectDialog(item) },
            onRefund = { item -> showRefundDialog(item) }
        )

        binding.rvCashierBookings.layoutManager = LinearLayoutManager(requireContext())
        binding.rvCashierBookings.adapter = adapter

        binding.chipPending.setOnClickListener { viewModel.applyFilter("PENDING") }
        binding.chipConfirmed.setOnClickListener { viewModel.applyFilter("CONFIRMED") }
        binding.chipHistory.setOnClickListener { viewModel.applyFilter("HISTORY") }

        observeViewModel()
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadBookings()
    }

    private fun showProofDialog(imageUrl: String) {
        val imageView = ImageView(requireContext()).apply {
            adjustViewBounds = true
            setPadding(32, 32, 32, 16)
            load(imageUrl) { crossfade(true) }
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Bukti Transfer DP")
            .setView(imageView)
            .setPositiveButton("Tutup", null)
            .show()
    }

    private fun showConfirmDialog(item: CashierBookingItem) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Konfirmasi Booking?")
            .setMessage("Pastikan dana DP sudah masuk sebelum mengonfirmasi pesanan ${item.customer?.name ?: "pelanggan"}.")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Konfirmasi") { _, _ ->
                viewModel.confirmBooking(item, currentCashierId)
            }
            .show()
    }

    private fun showRejectDialog(item: CashierBookingItem) {
        val etReason = EditText(requireContext()).apply {
            hint = "Contoh: Bukti transfer buram / DP tidak sesuai"
        }
        val wrapper = LinearLayout(requireContext()).apply {
            setPadding(48, 16, 48, 0)
            addView(etReason, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Tolak Booking?")
            .setView(wrapper)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Tolak Pesanan") { _, _ ->
                val reason = etReason.text.toString().trim().ifEmpty { "Ditolak oleh kasir" }
                viewModel.rejectBooking(item, currentCashierId, reason)
            }
            .show()
    }

    private fun showRefundDialog(item: CashierBookingItem) {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0)
        }

        val etAmount = EditText(requireContext()).apply {
            hint = "Nominal Refund (Rp)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText((item.dpAmount ?: 0).toString())
        }

        val methods = listOf("transfer", "cash")
        val spinnerMethod = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, methods)
        }

        val etReason = EditText(requireContext()).apply {
            hint = "Catatan pengembalian dana"
            setText(item.cancleReason ?: "Pengembalian DP booking batal/ditolak")
        }

        container.addView(etAmount)
        container.addView(spinnerMethod)
        container.addView(etReason)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Catat Pengembalian Dana")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan Refund") { _, _ ->
                val amount = etAmount.text.toString().toIntOrNull() ?: 0
                val method = spinnerMethod.selectedItem.toString()
                val reason = etReason.text.toString().trim().ifEmpty { "Refund DP" }
                viewModel.submitRefund(item.id, currentCashierId, amount, method, reason)
            }
            .show()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.state.collect { state ->
                        when (state) {
                            is CashierBookingState.Loading -> binding.progressBar.visibility = View.VISIBLE
                            is CashierBookingState.Success -> {
                                binding.progressBar.visibility = View.GONE
                                adapter.submitList(state.bookings)
                                binding.tvEmptyBooking.visibility =
                                    if (state.bookings.isEmpty()) View.VISIBLE else View.GONE
                            }
                            is CashierBookingState.Error -> binding.progressBar.visibility = View.GONE
                        }
                    }
                }

                launch {
                    viewModel.toastMessage.collect { msg ->
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}