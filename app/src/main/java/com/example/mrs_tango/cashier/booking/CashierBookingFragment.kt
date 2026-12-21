package com.example.mrs_tango.cashier.booking

import android.content.Context
import android.os.Bundle
import android.text.InputType
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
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
import com.example.mrs_tango.core.data.remote.SupabaseClient
import com.example.mrs_tango.databinding.FragmentCashierBookingBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    private fun showProofDialog(rawProof: String) {
        val rawValue = rawProof.trim()
        if (rawValue.isBlank()) {
            Toast.makeText(requireContext(), "Pelanggan belum mengunggah bukti DP", Toast.LENGTH_SHORT).show()
            return
        }

        val density = resources.displayMetrics.density
        val container = FrameLayout(requireContext()).apply {
            setPadding((16 * density).toInt(), (16 * density).toInt(), (16 * density).toInt(), 0)
        }

        val imageView = ImageView(requireContext()).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (360 * density).toInt()
            )
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
        }

        val progressBar = ProgressBar(requireContext()).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }

        container.addView(imageView)
        container.addView(progressBar)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Bukti Transfer DP")
            .setView(container)
            .setPositiveButton("Tutup", null)
            .show()

        viewLifecycleOwner.lifecycleScope.launch {
            val finalUrl = resolveAccessibleImageUrl(rawValue)
            Log.d(TAG_PROOF, "Raw: $rawValue | Final URL: $finalUrl")

            if (finalUrl.isBlank()) {
                progressBar.visibility = View.GONE
                context?.let {
                    Toast.makeText(
                        it,
                        "URL bukti DP tidak valid (cek Logcat: $TAG_PROOF)",
                        Toast.LENGTH_LONG
                    ).show()
                }
                return@launch
            }

            imageView.load(finalUrl) {
                crossfade(true)
                listener(
                    onSuccess = { _, _ ->
                        progressBar.visibility = View.GONE
                    },
                    onError = { _, result ->
                        progressBar.visibility = View.GONE
                        Log.e(
                            TAG_PROOF,
                            "Gagal load gambar ($finalUrl): ${result.throwable.message}",
                            result.throwable
                        )
                        context?.let {
                            Toast.makeText(
                                it,
                                "Gagal memuat gambar: ${result.throwable.localizedMessage}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                )
            }
        }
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

    private suspend fun resolveAccessibleImageUrl(rawValue: String): String {
        if (rawValue.startsWith("http://") || rawValue.startsWith("https://")) {
            return rawValue
        }

        if (rawValue.startsWith("content://") || rawValue.startsWith("file://")) {
            Log.e(TAG_PROOF, "Database menyimpan URI lokal HP customer, bukan URL Supabase Storage: $rawValue")
            return ""
        }

        val cleanPath = rawValue.removePrefix("/").removePrefix("$DP_BUCKET_NAME/")
        return withContext(Dispatchers.IO) {
            try {
                SupabaseClient.client.storage.from(DP_BUCKET_NAME).publicUrl(cleanPath)
                // Jika bucket PRIVATE, ganti baris di atas dengan:
                // SupabaseClient.client.storage.from(DP_BUCKET_NAME).createSignedUrl(cleanPath, 10.minutes)
            } catch (e: Exception) {
                Log.e(TAG_PROOF, "Gagal resolve URL Storage: ${e.message}", e)
                ""
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val DP_BUCKET_NAME = "dp-proofs" // Pastikan sama persis dengan nama bucket di Supabase Storage
        private const val TAG_PROOF = "CashierBookingProof"
    }
}