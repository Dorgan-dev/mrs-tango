package com.example.mrs_tango.core.ui.device

import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import coil.load
import com.example.mrs_tango.R
import com.example.mrs_tango.core.data.model.DeviceFullDetail
import com.example.mrs_tango.core.utils.toRupiah
import com.example.mrs_tango.customer.booking.CustomerBookingFragment
import com.example.mrs_tango.databinding.FragmentCustomerDeviceDetailBinding
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlinx.coroutines.launch

class DeviceDetailBottomSheet : BottomSheetDialogFragment() {

    private var _binding: FragmentCustomerDeviceDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DeviceDetailViewModel by viewModels()

    private lateinit var gameAdapter: DeviceGameAdapter
    private lateinit var photoAdapter: DevicePhotoAdapter
    private lateinit var rateAdapter: DeviceRateAdapter

    private var deviceId: String = ""
    private var isStaffMode: Boolean = false
    private var currentDetail: DeviceFullDetail? = null

    /** Callback opsional (dipakai Owner/Kasir untuk aksi Kelola Game Perangkat) */
    var onPrimaryActionClick: ((DeviceFullDetail) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deviceId = arguments?.getString(ARG_DEVICE_ID).orEmpty()
        isStaffMode = arguments?.getBoolean(ARG_IS_STAFF_MODE, false) ?: false
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCustomerDeviceDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onStart() {
        super.onStart()
        val sheet = (dialog as? BottomSheetDialog)
            ?.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
        sheet?.let {
            it.layoutParams.height = (resources.displayMetrics.heightPixels * 0.90).toInt()
            val behavior = BottomSheetBehavior.from(it)
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
            behavior.skipCollapsed = true
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerViews()
        setupActionButton()
        observeViewModel()

        if (deviceId.isNotBlank()) {
            viewModel.loadDetail(deviceId)
        } else {
            Toast.makeText(requireContext(), "ID perangkat tidak valid", Toast.LENGTH_SHORT).show()
            dismiss()
        }
    }

    private fun setupRecyclerViews() {
        gameAdapter = DeviceGameAdapter()
        binding.rvDeviceGames.layoutManager = LinearLayoutManager(requireContext())
        binding.rvDeviceGames.adapter = gameAdapter

        photoAdapter = DevicePhotoAdapter { clickedUrl ->
            loadMainPhoto(clickedUrl)
        }
        binding.rvDevicePhotos.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvDevicePhotos.adapter = photoAdapter

        rateAdapter = DeviceRateAdapter()
        binding.rvDeviceRates.layoutManager = LinearLayoutManager(requireContext())
        binding.rvDeviceRates.adapter = rateAdapter
    }

    private fun setupActionButton() {
        binding.btnBooking.text = if (isStaffMode) "Kelola Game Perangkat" else "Booking Perangkat"
        binding.btnBooking.setOnClickListener {
            val detail = currentDetail ?: return@setOnClickListener

            // Jika ada callback custom (mode staff / override), jalankan callback
            val customAction = onPrimaryActionClick
            if (customAction != null) {
                customAction.invoke(detail)
                return@setOnClickListener
            }

            // Default mode Customer: buka CustomerBookingFragment
            if (!isStaffMode) {
                val pricePerHour = detail.getActiveHourlyRate()
                    .takeIf { it > 0 }?.toDouble()
                    ?: 15000.0

                val bookingFragment = CustomerBookingFragment.newInstance(
                    deviceId = detail.id,
                    deviceName = detail.name,
                    pricePerHour = pricePerHour
                )

                requireActivity().supportFragmentManager
                    .beginTransaction()
                    .replace(R.id.fragment_container, bookingFragment)
                    .addToBackStack(null)
                    .commit()

                dismiss()
            }
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    when (state) {
                        is DeviceDetailState.Loading -> {
                            binding.btnBooking.isEnabled = false
                        }
                        is DeviceDetailState.Success -> {
                            currentDetail = state.detail
                            bindDeviceDetail(state.detail)
                        }
                        is DeviceDetailState.Error -> {
                            Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }
    }

    @SuppressLint("SetTextI18n")
    private fun bindDeviceDetail(detail: DeviceFullDetail) {
        // A. Informasi Utama Perangkat
        binding.tvDetailName.text = detail.name
        loadMainPhoto(detail.getPrimaryImageUrl())
        bindStatusBadge(detail.status)

        val hourlyRate = detail.getActiveHourlyRate()
        binding.tvDetailPrice.text = if (hourlyRate > 0) {
            "${hourlyRate.toRupiah()} / jam"
        } else {
            "Tarif belum diatur"
        }

        // B. Deskripsi Lengkap Perangkat (mendukung teks panjang)
        binding.tvDetailDescription.text = detail.description?.ifBlank { null }
            ?: "Belum ada deskripsi untuk perangkat ini."

        // Informasi Spesifikasi Perangkat (Konsol & TV)
        binding.tvDetailConsole.text = "Konsol: ${detail.consolType.ifBlank { "-" }}"
        binding.tvDetailConsoleSn.text = "Serial Number: ${detail.consoleSn.ifBlank { "-" }}"
        binding.tvDetailTvName.text = "TV: ${detail.tvName?.ifBlank { null } ?: "-"}"
        binding.tvDetailTvSn.text = "TV Serial Number: ${detail.tvSn?.ifBlank { null } ?: "-"}"
        binding.tvDetailTvIp.text = "IP Address: ${detail.tvIpAddress?.ifBlank { null } ?: "-"}"
        binding.tvDetailTvMac.text = "MAC Address: ${detail.tvMacAddress?.ifBlank { null } ?: "-"}"

        // C. Daftar Game Terinstal
        val games = detail.getInstalledGames()
        gameAdapter.submitList(games)
        binding.tvGameEmpty.visibility = if (games.isEmpty()) View.VISIBLE else View.GONE
        binding.rvDeviceGames.visibility = if (games.isEmpty()) View.GONE else View.VISIBLE

        // Galeri Foto & Daftar Tarif
        photoAdapter.submitList(detail.images.sortedBy { it.sortOrder })
        rateAdapter.submitList(detail.rates)

        // Atur state tombol bawah
        if (isStaffMode) {
            binding.btnBooking.isEnabled = true
            binding.btnBooking.text = "Kelola Game Perangkat"
            binding.btnBooking.backgroundTintList =
                ColorStateList.valueOf(resources.getColor(R.color.dark_green, null))
        } else {
            val statusLower = detail.status.lowercase()
            val canBook = statusLower == "available"
            binding.btnBooking.isEnabled = canBook
            binding.btnBooking.text = when (statusLower) {
                "available" -> "Booking Perangkat"
                "maintenance" -> "Sedang Perbaikan (Tidak Bisa Dibooking)"
                "booked" -> "Sudah Dibooking"
                "in_use" -> "Sedang Dipakai"
                else -> "Perangkat Tidak Tersedia"
            }
            binding.btnBooking.backgroundTintList = ColorStateList.valueOf(
                if (canBook) resources.getColor(R.color.dark_green, null)
                else Color.parseColor("#9E9E9E")
            )
        }
    }

    private fun loadMainPhoto(url: String?) {
        binding.imgDetail.load(url) {
            crossfade(true)
            placeholder(R.drawable.ic_launcher_background)
            error(R.drawable.ic_launcher_background)
        }
    }

    private fun bindStatusBadge(status: String) {
        val (label, bgHex, textHex) = when (status.lowercase()) {
            "available" -> Triple("Available", "#E8F5E9", "#1B5E20")
            "booked" -> Triple("Booked", "#FFF3E0", "#E65100")
            "in_use" -> Triple("In Use", "#E3F2FD", "#1565C0")
            "maintenance" -> Triple("Perbaikan", "#FFEBEE", "#C62828")
            else -> Triple(status.uppercase(), "#EEEEEE", "#424242")
        }
        binding.tvDetailStatus.text = label
        binding.tvDetailStatus.setTextColor(Color.parseColor(textHex))
        binding.tvDetailStatus.backgroundTintList = ColorStateList.valueOf(Color.parseColor(bgHex))
    }

    /** Dipanggil jika daftar game baru saja diperbarui dari dialog Kelola Game */
    fun refreshDetail() {
        if (deviceId.isNotBlank()) viewModel.loadDetail(deviceId)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_DEVICE_ID = "arg_device_id"
        private const val ARG_IS_STAFF_MODE = "arg_is_staff_mode"

        fun newInstance(deviceId: String, isStaffMode: Boolean = false): DeviceDetailBottomSheet {
            return DeviceDetailBottomSheet().apply {
                arguments = Bundle().apply {
                    putString(ARG_DEVICE_ID, deviceId)
                    putBoolean(ARG_IS_STAFF_MODE, isStaffMode)
                }
            }
        }
    }
}