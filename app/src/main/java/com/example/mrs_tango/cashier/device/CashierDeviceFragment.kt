package com.example.mrs_tango.cashier.device

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.mrs_tango.core.data.model.CashierDeviceItem
import com.example.mrs_tango.core.ui.device.DeviceDetailBottomSheet
import com.example.mrs_tango.core.ui.game.DeviceGamePickerBottomSheet
import com.example.mrs_tango.databinding.FragmentCashierDeviceBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class CashierDeviceFragment : Fragment() {

    private var _binding: FragmentCashierDeviceBinding? = null
    private val binding get() = _binding!!
    private val viewModel: CashierDeviceViewModel by viewModels()
    private lateinit var adapter: CashierDeviceAdapter
    private var currentCashierId: String = ""

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCashierDeviceBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        currentCashierId = requireContext()
            .getSharedPreferences("user_pref", Context.MODE_PRIVATE)
            .getString("user_id", "") ?: ""

        adapter = CashierDeviceAdapter(
            onDetailClick = { device -> openDeviceDetail(device) },
            onToggleStatusClick = { device -> showStatusConfirmDialog(device) }
        )

        binding.rvCashierDevices.layoutManager = LinearLayoutManager(requireContext())
        binding.rvCashierDevices.adapter = adapter

        binding.chipFilterAll.setOnClickListener { viewModel.applyFilter("ALL") }
        binding.chipFilterAvailable.setOnClickListener { viewModel.applyFilter("AVAILABLE") }
        binding.chipFilterMaintenance.setOnClickListener { viewModel.applyFilter("MAINTENANCE") }
        binding.chipFilterBusy.setOnClickListener { viewModel.applyFilter("BUSY") }

        observeViewModel()
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadDevices()
    }

    private fun openDeviceDetail(device: CashierDeviceItem) {
        val detailSheet = DeviceDetailBottomSheet.newInstance(
            deviceId = device.id,
            isStaffMode = true
        )
        detailSheet.onPrimaryActionClick = { detail ->
            val pickerSheet = DeviceGamePickerBottomSheet.newInstance(
                deviceId = detail.id,
                deviceName = detail.name
            )
            pickerSheet.onSaved = {
                detailSheet.refreshDetail()
                viewModel.loadDevices() // Perbarui angka jumlah game pada kartu
            }
            pickerSheet.show(parentFragmentManager, "DeviceGamePicker")
        }
        detailSheet.show(parentFragmentManager, "CashierDeviceDetail")
    }

    private fun showStatusConfirmDialog(device: CashierDeviceItem) {
        val toMaintenance = !device.status.equals("maintenance", true)
        val title = if (toMaintenance) {
            "Tandai Unit Perbaikan?"
        } else {
            "Kembalikan Unit ke Tersedia?"
        }
        val hintText = if (toMaintenance) {
            "Catatan kerusakan (opsional, mis. stik drift / layar kedip)"
        } else {
            "Catatan perbaikan selesai (opsional)"
        }

        val etNote = EditText(requireContext()).apply {
            hint = hintText
        }
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 16, 48, 0)
            addView(etNote)
        }

        val actionLabel = if (toMaintenance) "Set Perbaikan" else "Set Tersedia"
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setMessage(
                if (toMaintenance) {
                    "${device.name} tidak akan bisa dibooking maupun dipakai walk-in selama berstatus Perbaikan."
                } else {
                    "${device.name} akan kembali tampil sebagai unit Tersedia untuk booking & walk-in."
                }
            )
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton(actionLabel) { _, _ ->
                viewModel.toggleMaintenanceStatus(
                    device = device,
                    cashierId = currentCashierId,
                    note = etNote.text.toString()
                )
            }
            .show()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.state.collect { state ->
                        when (state) {
                            is CashierDeviceState.Loading -> binding.progressBar.visibility = View.VISIBLE
                            is CashierDeviceState.Success -> {
                                binding.progressBar.visibility = View.GONE
                                adapter.submitList(state.devices)
                                binding.tvEmptyDevice.visibility =
                                    if (state.devices.isEmpty()) View.VISIBLE else View.GONE
                            }
                            is CashierDeviceState.Error -> binding.progressBar.visibility = View.GONE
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