package com.example.mrs_tango.customer.home

import android.content.Context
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
import com.example.mrs_tango.core.base.BaseDrawerActivity
import com.example.mrs_tango.core.data.repository.SessionRepository
import com.example.mrs_tango.core.ui.device.DeviceDetailBottomSheet
import com.example.mrs_tango.core.utils.Result
import com.example.mrs_tango.customer.booking.CustomerBookingFragment
import com.example.mrs_tango.databinding.FragmentCustomerHomeBinding
import com.example.mrs_tango.owner.device.DeviceListState
import com.example.mrs_tango.owner.device.DeviceViewModel
import kotlinx.coroutines.launch

class CustomerHomeFragment : Fragment() {
    private var _binding: FragmentCustomerHomeBinding? = null
    private val binding get() = _binding!!
    private val deviceViewModel: DeviceViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCustomerHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.rvConsoles.setHasFixedSize(true)
        observeDevices()

        val baseActivity = activity as? BaseDrawerActivity
        baseActivity?.unlockDrawer()
        binding.iconMenu.setOnClickListener { baseActivity?.openDrawer() }
    }

    override fun onResume() {
        super.onResume()
        deviceViewModel.fetchDevices()
        checkActiveSession()
    }

    // Mengamati perubahan daftar perangkat dari ViewModel untuk memperbarui RecyclerView atau menampilkan pesan error.
    private fun observeDevices() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                deviceViewModel.listState.collect { state ->
                    val b = _binding ?: return@collect
                    val ctx = context ?: return@collect
                    when (state) {
                        is DeviceListState.Loading -> Unit
                        is DeviceListState.Success -> {
                            b.rvConsoles.adapter = CustomerDeviceAdapter(state.devices) { selectedDevice ->
                                val deviceId = selectedDevice.id
                                if (deviceId.isNullOrBlank()) {
                                    context?.let { safeCtx ->
                                        Toast.makeText(safeCtx, "ID perangkat tidak ditemukan", Toast.LENGTH_SHORT).show()
                                    }
                                    return@CustomerDeviceAdapter
                                }

                                val detailSheet = DeviceDetailBottomSheet.newInstance(
                                    deviceId = deviceId,
                                    isStaffMode = false
                                )
                                detailSheet.onPrimaryActionClick = onPrimaryActionClick@{ detail ->
                                    if (!isAdded) return@onPrimaryActionClick

                                    // Guard tambahan agar unit non-available tetap tidak bisa masuk ke form booking
                                    if (!detail.status.equals("available", ignoreCase = true)) {
                                        context?.let { safeCtx ->
                                            Toast.makeText(
                                                safeCtx,
                                                "Perangkat sedang tidak tersedia (${detail.status})",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        return@onPrimaryActionClick
                                    }

                                    val hostContainerId = this@CustomerHomeFragment.id
                                    if (hostContainerId == View.NO_ID || hostContainerId == 0) {
                                        context?.let { safeCtx ->
                                            Toast.makeText(safeCtx, "Container navigasi tidak ditemukan", Toast.LENGTH_SHORT).show()
                                        }
                                        return@onPrimaryActionClick
                                    }

                                    val activeRate = detail.getActiveHourlyRate()
                                    val bookingFragment = CustomerBookingFragment.newInstance(
                                        deviceId = detail.id,
                                        deviceName = detail.name,
                                        pricePerHour = if (activeRate > 0) activeRate.toDouble() else null
                                    )

                                    val fm = parentFragmentManager
                                    detailSheet.dismiss()
                                    fm.beginTransaction()
                                        .replace(hostContainerId, bookingFragment)
                                        .addToBackStack(null)
                                        .commit()
                                }
                                detailSheet.show(parentFragmentManager, "DetailBottomSheet")
                            }
                        }
                        is DeviceListState.Error -> {
                            Toast.makeText(ctx, "Gagal memuat perangkat: ${state.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }
    }

    // Memeriksa sesi bermain aktif milik pelanggan dan menampilkan atau menyembunyikan kartu informasi sesi.
    private fun checkActiveSession() {
        val ctx = context ?: return
        val customerId = ctx.getSharedPreferences("user_pref", Context.MODE_PRIVATE)
            .getString("user_id", "") ?: ""
        if (customerId.isEmpty()) return

        viewLifecycleOwner.lifecycleScope.launch {
            when (val res = SessionRepository().getActiveSessionForCustomer(customerId)) {
                is Result.Success -> {
                    val b = _binding ?: return@launch
                    val session = res.data
                    if (session != null) {
                        b.cardActiveSession.visibility = View.VISIBLE
                        val unitName = session.device?.name ?: "Unit PS"
                        val typeLabel = if (session.sessionType == "free_play") "OPEN BILL" else "PER JAM"
                        val startJam = extractHourMinute(session.startedAt)
                        val endJam = session.plannedEndAt?.let { extractHourMinute(it) }

                        b.tvActiveSessionDevice.text = unitName
                        b.tvActiveSessionType.text = typeLabel
                        b.tvActiveSessionTime.text = if (endJam != null) {
                            "Mulai: $startJam • Estimasi Selesai: $endJam"
                        } else {
                            "Mulai: $startJam • Mode Open Bill"
                        }
                    } else {
                        b.cardActiveSession.visibility = View.GONE
                    }
                }
                is Result.Error -> _binding?.cardActiveSession?.visibility = View.GONE
                else -> Unit
            }
        }
    }

    // Mengambil bagian jam dan menit (HH:mm) dari string timestamp ISO atau tanggal-waktu.
    private fun extractHourMinute(isoTimestamp: String?): String {
        if (isoTimestamp.isNullOrBlank()) return "-"
        val timePart = isoTimestamp.substringAfter("T", isoTimestamp.substringAfter(" ", ""))
        return if (timePart.length >= 5) timePart.take(5) else isoTimestamp
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}