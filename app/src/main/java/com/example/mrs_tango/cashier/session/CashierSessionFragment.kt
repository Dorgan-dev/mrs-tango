package com.example.mrs_tango.cashier.session

import android.content.Context
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.mrs_tango.cashier.transaction.CashierCheckoutBottomSheet
import com.example.mrs_tango.core.data.model.CashierBookingItem
import com.example.mrs_tango.core.data.model.CashierSessionItem
import com.example.mrs_tango.core.utils.toRupiah
import com.example.mrs_tango.databinding.FragmentCashierSessionBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class CashierSessionFragment : Fragment() {

    private var _binding: FragmentCashierSessionBinding? = null
    private val binding get() = _binding!!

    private val viewModel: CashierSessionViewModel by viewModels()
    private lateinit var activeAdapter: CashierActiveSessionAdapter
    private lateinit var readyBookingAdapter: CashierReadyBookingAdapter

    private var currentCashierId: String = ""
    private var showingActiveTab: Boolean = true
    private var latestData = CashierSessionUiData()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCashierSessionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        currentCashierId = requireContext()
            .getSharedPreferences("user_pref", Context.MODE_PRIVATE)
            .getString("user_id", "") ?: ""

        activeAdapter = CashierActiveSessionAdapter(
            onExtendClick = { session -> showExtendDialog(session) },
            onCancelClick = { session -> showCancelSessionDialog(session) },
            onCheckoutClick = { session -> openCheckoutSheet(session) }
        )

        readyBookingAdapter = CashierReadyBookingAdapter { booking ->
            showStartBookingDialog(booking)
        }

        binding.rvSessionList.layoutManager = LinearLayoutManager(requireContext())
        binding.rvSessionList.adapter = activeAdapter

        binding.chipActiveSessions.setOnClickListener {
            showingActiveTab = true
            renderCurrentTab()
        }
        binding.chipReadyBookings.setOnClickListener {
            showingActiveTab = false
            renderCurrentTab()
        }

        binding.fabWalkIn.setOnClickListener {
            showWalkInDialog()
        }

        observeViewModel()
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadAll()
    }

    private fun renderCurrentTab() {
        if (showingActiveTab) {
            binding.rvSessionList.adapter = activeAdapter
            activeAdapter.submitList(latestData.activeSessions)
            binding.tvEmptySession.text = "Belum ada sesi bermain aktif"
            binding.tvEmptySession.visibility =
                if (latestData.activeSessions.isEmpty()) View.VISIBLE else View.GONE
        } else {
            binding.rvSessionList.adapter = readyBookingAdapter
            readyBookingAdapter.submitList(latestData.readyBookings)
            binding.tvEmptySession.text = "Tidak ada booking terkonfirmasi yang siap main"
            binding.tvEmptySession.visibility =
                if (latestData.readyBookings.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun showStartBookingDialog(booking: CashierBookingItem) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Mulai Sesi dari Booking?")
            .setMessage(
                "Mulai bermain di ${booking.device?.name ?: "Unit PS"} untuk ${booking.customer?.name ?: "Pelanggan"}?"
            )
            .setNegativeButton("Batal", null)
            .setPositiveButton("Mulai Sekarang") { _, _ ->
                viewModel.startFromBooking(booking, currentCashierId)
            }
            .show()
    }

    private fun showWalkInDialog() {
        val devices = viewModel.getAvailableDevices()
        if (devices.isEmpty()) {
            viewModel.loadAll()
            Toast.makeText(
                requireContext(),
                "Tidak ada unit PS yang tersedia saat ini (semua unit sedang dipakai atau sedang memuat data)",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0)
        }

        val deviceLabels = devices.map {
            "${it.name ?: "Unit"} (${it.consolType ?: "-"}) - ${it.getActiveHourlyRate().toRupiah()}/jam"
        }
        val spinnerDevice = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, deviceLabels)
        }

        val sessionTypes = listOf("Per Jam (Paket)", "Open Bill (Free Play)")
        val spinnerType = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, sessionTypes)
        }

        val tvDurationLabel = TextView(requireContext()).apply {
            text = "Durasi Bermain (Jam):"
            setPadding(0, 16, 0, 4)
        }
        val etHours = EditText(requireContext()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText("1")
        }

        spinnerType.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                val isPerHour = pos == 0
                tvDurationLabel.visibility = if (isPerHour) View.VISIBLE else View.GONE
                etHours.visibility = if (isPerHour) View.VISIBLE else View.GONE
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        container.addView(TextView(requireContext()).apply { text = "Pilih Unit PS:" })
        container.addView(spinnerDevice)
        container.addView(TextView(requireContext()).apply {
            text = "Mode Bermain:"
            setPadding(0, 16, 0, 4)
        })
        container.addView(spinnerType)
        container.addView(tvDurationLabel)
        container.addView(etHours)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Mulai Sesi Walk-In")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Mulai") { _, _ ->
                val selectedDevice = devices[spinnerDevice.selectedItemPosition]
                val typeValue = if (spinnerType.selectedItemPosition == 0) "per_hour" else "free_play"
                val hours = (etHours.text.toString().toIntOrNull() ?: 1).coerceAtLeast(1)
                viewModel.startWalkIn(selectedDevice, typeValue, hours, currentCashierId)
            }
            .show()
    }

    private fun showExtendDialog(session: CashierSessionItem) {
        val etExtra = EditText(requireContext()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            hint = "Jumlah jam tambahan"
            setText("1")
        }
        val wrapper = LinearLayout(requireContext()).apply {
            setPadding(48, 16, 48, 0)
            addView(etExtra, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Tambah Waktu — ${session.device?.name ?: "Unit PS"}")
            .setView(wrapper)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Tambah") { _, _ ->
                val hours = (etExtra.text.toString().toIntOrNull() ?: 1).coerceAtLeast(1)
                viewModel.extendSession(session, hours)
            }
            .show()
    }

    private fun showCancelSessionDialog(session: CashierSessionItem) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Batalkan Sesi Aktif?")
            .setMessage("Sesi ${session.device?.name ?: "Unit PS"} akan dibatalkan tanpa transaksi dan unit kembali berstatus available.")
            .setNegativeButton("Tidak", null)
            .setPositiveButton("Ya, Batalkan") { _, _ ->
                viewModel.cancelSession(session, currentCashierId)
            }
            .show()
    }

    private fun openCheckoutSheet(session: CashierSessionItem) {
        CashierCheckoutBottomSheet(
            session = session,
            cashierId = currentCashierId,
            onCheckoutSuccess = { viewModel.loadAll() }
        ).show(parentFragmentManager, "CashierCheckoutSheet")
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.state.collect { state ->
                        when (state) {
                            is CashierSessionState.Loading -> binding.progressBar.visibility = View.VISIBLE
                            is CashierSessionState.Success -> {
                                binding.progressBar.visibility = View.GONE
                                latestData = state.data
                                binding.chipActiveSessions.text =
                                    "Sesi Aktif (${latestData.activeSessions.size})"
                                binding.chipReadyBookings.text =
                                    "Booking Siap Main (${latestData.readyBookings.size})"
                                renderCurrentTab()
                            }
                            is CashierSessionState.Error -> binding.progressBar.visibility = View.GONE
                        }
                    }
                }

                launch {
                    viewModel.toastMessage.collect { msg ->
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                    }
                }

                // Refresh tampilan durasi berjalan & sisa waktu setiap 30 detik
                launch {
                    while (isActive) {
                        delay(30_000L)
                        if (showingActiveTab && latestData.activeSessions.isNotEmpty()) {
                            activeAdapter.notifyDataSetChanged()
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
}