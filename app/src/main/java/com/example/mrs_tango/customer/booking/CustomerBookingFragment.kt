package com.example.mrs_tango.customer.booking

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.load
import com.example.mrs_tango.R
import com.example.mrs_tango.core.base.BaseDrawerActivity
import com.example.mrs_tango.core.data.model.BookingModel
import com.example.mrs_tango.core.data.model.DeviceDetailsModel
import com.example.mrs_tango.core.data.model.StoreSettingsForm
import com.example.mrs_tango.core.data.repository.OwnerSettingsRepository
import com.example.mrs_tango.core.utils.ImageCompressor
import com.example.mrs_tango.core.utils.QrisDynamicGenerator
import com.example.mrs_tango.core.utils.Result
import com.example.mrs_tango.core.utils.toRupiah
import com.example.mrs_tango.databinding.FragmentCustomerBookingBinding
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class CustomerBookingFragment : Fragment() {

    private var _binding: FragmentCustomerBookingBinding? = null
    private val binding get() = _binding!!

    private val viewModel: BookingViewModel by viewModels()
    private val settingsRepository = OwnerSettingsRepository()

    private var deviceId: String = ""
    private var currentDevice: DeviceDetailsModel? = null
    private var currentSettings: StoreSettingsForm? = null
    private var qrisRenderJob: Job? = null

    private var selectedDate: String = ""
    private var selectedHour: Int = 12
    private var selectedMinute: Int = 0
    private var selectedDurationHours: Int = 1
    private var selectedTimeType: String = "per_hour" // "per_hour" atau "free_play"
    private var selectedProofUri: Uri? = null
    private var calculatedEstimatedCost: Int? = null
    private var calculatedDpAmount: Int = 0

    private val pickProofLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedProofUri = uri
            binding.ivDpProofPreview.load(uri) { crossfade(true) }
            binding.tvPickDpHint.text = "Ganti foto bukti transfer"
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCustomerBookingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        (activity as? BaseDrawerActivity)?.setToolbarBackMode("Form Booking")

        deviceId = arguments?.getString("EXTRA_DEVICE_ID") ?: ""
        if (deviceId.isEmpty()) {
            Toast.makeText(requireContext(), "ID perangkat tidak ditemukan", Toast.LENGTH_SHORT).show()
            parentFragmentManager.popBackStack()
            return
        }

        initDefaultDateTime()
        setupListeners()
        observeViewModel()

        viewModel.loadBookingFormData(deviceId)
        loadStoreSettings()
    }

    private fun initDefaultDateTime() {
        val calendar = Calendar.getInstance()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        val argDate = arguments?.getString("EXTRA_USAGE_DATE")
        val argHour = arguments?.getInt("EXTRA_START_HOUR", -1) ?: -1

        selectedDate = if (!argDate.isNullOrBlank()) argDate else dateFormat.format(calendar.time)
        selectedHour = if (argHour in 0..23) argHour else calendar.get(Calendar.HOUR_OF_DAY)
        selectedMinute = 0

        binding.etUsageDate.setText(selectedDate)
        binding.etStartTime.setText(String.format(Locale.US, "%02d:%02d", selectedHour, selectedMinute))
        binding.tilDuration.editText?.setText(selectedDurationHours.toString())
    }

    private fun setupListeners() {
        binding.etUsageDate.setOnClickListener {
            val constraintsBuilder = CalendarConstraints.Builder()
                .setValidator(DateValidatorPointForward.now())

            val datePickerBuilder = MaterialDatePicker.Builder.datePicker()
                .setTitleText("Pilih Tanggal Bermain")
                .setCalendarConstraints(constraintsBuilder.build())

            if (selectedDate.isNotBlank()) {
                try {
                    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                    sdf.parse(selectedDate)?.time?.let { selection ->
                        datePickerBuilder.setSelection(selection)
                    }
                } catch (_: Exception) {
                }
            }

            val datePicker = datePickerBuilder.build()

            datePicker.addOnPositiveButtonClickListener { selection ->
                val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                formatter.timeZone = TimeZone.getTimeZone("UTC")
                selectedDate = formatter.format(Date(selection))
                binding.etUsageDate.setText(selectedDate)
            }
            datePicker.show(parentFragmentManager, "DATE_PICKER")
        }

        binding.etStartTime.setOnClickListener {
            val timePicker = MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_24H)
                .setHour(selectedHour)
                .setMinute(selectedMinute)
                .setTitleText("Pilih Jam Bermain")
                .setInputMode(MaterialTimePicker.INPUT_MODE_CLOCK)
                .build()

            timePicker.addOnPositiveButtonClickListener {
                selectedHour = timePicker.hour
                selectedMinute = timePicker.minute
                binding.etStartTime.setText(String.format(Locale.US, "%02d:%02d", selectedHour, selectedMinute))
                recalculatePriceAndDp()
            }

            timePicker.show(parentFragmentManager, "TIME_PICKER")
        }

        binding.tilDuration.editText?.doAfterTextChanged { editable ->
            val hours = editable?.toString()?.toIntOrNull()
            selectedDurationHours = if (hours != null && hours > 0) hours else 1
            recalculatePriceAndDp()
        }

        binding.rgBookingType.setOnCheckedChangeListener { _, checkedId ->
            selectedTimeType = if (checkedId == R.id.rbOpenBill) "free_play" else "per_hour"
            binding.tilDuration.visibility = if (selectedTimeType == "per_hour") View.VISIBLE else View.GONE
            recalculatePriceAndDp()
        }

        binding.cardPickDpProof.setOnClickListener {
            pickProofLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        binding.btnConfirmBooking.setOnClickListener {
            validateAndSubmit()
        }
    }

    @SuppressLint("SetTextI18n")
    private fun loadStoreSettings() {
        viewLifecycleOwner.lifecycleScope.launch {
            when (val res = settingsRepository.getSettings()) {
                is Result.Success -> {
                    currentSettings = res.data
                    renderDynamicQris()
                }
                is Result.Error -> {
                    val b = _binding ?: return@launch
                    b.ivQrisCode.visibility = View.GONE
                    b.tvStorePaymentTitle.text = "QRIS gagal dimuat: ${res.message}"
                }

                else -> {}
            }
        }
    }

    @SuppressLint("SetTextI18n")
    private fun recalculatePriceAndDp() {
        val device = currentDevice ?: return

        if (selectedTimeType == "per_hour") {
            val total = device.calculateTotalCost(selectedHour, selectedMinute, selectedDurationHours)
            val dp = total / 2
            val endHour = (selectedHour + selectedDurationHours) % 24
            val endTimeFormatted = String.format(Locale.US, "%02d:%02d", endHour, selectedMinute)

            calculatedEstimatedCost = total
            calculatedDpAmount = dp

            binding.tvEndTimeInfo.text = "Perkiraan Selesai: $endTimeFormatted"
            binding.tvEstimatedCost.text = "Estimasi Biaya: ${total.toRupiah()}"
            binding.tvEstimatedTotal.text = "Estimasi Total ($selectedDurationHours Jam): ${total.toRupiah()}"
            binding.tvDpRequired.text = "Wajib DP (50%): ${dp.toRupiah()}"
        } else {
            val firstHourRate = device.getRateAt(selectedHour, selectedMinute)?.pricePerHour ?: 0

            calculatedEstimatedCost = null
            calculatedDpAmount = firstHourRate

            binding.tvEndTimeInfo.text = "Perkiraan Selesai: Fleksibel (Open Bill)"
            binding.tvEstimatedCost.text = "Tarif Jam Pertama: ${firstHourRate.toRupiah()}"
            binding.tvEstimatedTotal.text = "Estimasi Total: Dihitung saat selesai (Open Bill)"
            binding.tvDpRequired.text = "Wajib DP (Tarif 1 Jam): ${firstHourRate.toRupiah()}"
        }

        // Perbarui QRIS setiap kali nominal DP berubah
        renderDynamicQris()
    }

    @SuppressLint("SetTextI18n")
    private fun renderDynamicQris() {
        val b = _binding ?: return
        val amount = calculatedDpAmount

        if (amount <= 0) {
            qrisRenderJob?.cancel()
            b.ivQrisCode.visibility = View.GONE
            b.tvStorePaymentTitle.text = "Menunggu perhitungan nominal DP..."
            return
        }

        val settings = currentSettings
        if (settings == null) {
            b.ivQrisCode.visibility = View.GONE
            b.tvStorePaymentTitle.text = "Memuat QRIS toko..."
            return
        }

        val merchantName = QrisDynamicGenerator.resolveMerchantName(settings)
        when (val qrisRes = QrisDynamicGenerator.buildDynamicPayload(
            staticPayload = settings.qrisPayload,
            amount = amount,
            merchantNameOverride = merchantName
        )) {
            is Result.Success -> {
                val generated = qrisRes.data
                val label = generated.appliedMerchantName.ifEmpty { "QRIS Toko" }
                b.tvStorePaymentTitle.text = "Scan QRIS — $label (${amount.toRupiah()})"

                // Batalkan render sebelumnya agar tidak tumpang tindih saat user mengetik durasi
                qrisRenderJob?.cancel()
                qrisRenderJob = viewLifecycleOwner.lifecycleScope.launch {
                    val bitmap = withContext(Dispatchers.Default) {
                        QrisDynamicGenerator.generateQrBitmap(generated.payload, sizePx = 560)
                    }
                    val safeBinding = _binding ?: return@launch
                    if (bitmap != null) {
                        safeBinding.ivQrisCode.visibility = View.VISIBLE
                        safeBinding.ivQrisCode.setImageBitmap(bitmap)
                    } else {
                        safeBinding.ivQrisCode.visibility = View.GONE
                        context?.let {
                            Toast.makeText(it, "Gagal merender gambar QRIS", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            is Result.Error -> {
                qrisRenderJob?.cancel()
                b.ivQrisCode.visibility = View.GONE
                b.tvStorePaymentTitle.text = "QRIS belum siap: ${qrisRes.message}"
            }

            else -> {}
        }
    }

    private fun validateAndSubmit() {
        val prefs = requireContext().getSharedPreferences("user_pref", Context.MODE_PRIVATE)
        val customerId = prefs.getString("user_id", "") ?: ""

        if (customerId.isEmpty()) {
            Toast.makeText(requireContext(), "Silakan login ulang terlebih dahulu", Toast.LENGTH_SHORT).show()
            return
        }
        if (selectedDate.isEmpty()) {
            Toast.makeText(requireContext(), "Pilih tanggal bermain terlebih dahulu", Toast.LENGTH_SHORT).show()
            return
        }
        if (selectedTimeType == "per_hour") {
            val rawDuration = binding.tilDuration.editText?.text?.toString()?.toIntOrNull() ?: 0
            if (rawDuration <= 0) {
                binding.tilDuration.error = "Durasi minimal 1 jam"
                return
            }
            binding.tilDuration.error = null
        }

        val proofUri = selectedProofUri
        if (proofUri == null) {
            Toast.makeText(requireContext(), "Unggah foto bukti transfer DP terlebih dahulu", Toast.LENGTH_SHORT).show()
            return
        }

        val compressedBytes = ImageCompressor.compressUri(requireContext(), proofUri, maxDimension = 1024, quality = 75)
        if (compressedBytes == null) {
            Toast.makeText(requireContext(), "Gagal memproses gambar bukti transfer", Toast.LENGTH_SHORT).show()
            return
        }

        val startTimeStr = String.format(Locale.US, "%02d:%02d:00", selectedHour, selectedMinute)
        val endTimeStr = if (selectedTimeType == "per_hour") {
            val endHour = (selectedHour + selectedDurationHours) % 24
            String.format(Locale.US, "%02d:%02d:00", endHour, selectedMinute)
        } else {
            null
        }
        val durationMins = if (selectedTimeType == "per_hour") selectedDurationHours * 60 else null

        val expiresCalendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            add(Calendar.MINUTE, 15)
        }
        val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val booking = BookingModel(
            deviceId = deviceId,
            customerId = customerId,
            usageDate = selectedDate,
            startTime = startTimeStr,
            timeType = selectedTimeType,
            endTime = endTimeStr,
            durationMinutes = durationMins,
            estimatedCost = calculatedEstimatedCost,
            dpAmount = calculatedDpAmount,
            status = "pending",
            expiresAt = isoFormat.format(expiresCalendar.time)
        )
        viewModel.submitBooking(booking, compressedBytes)
    }

    // Contoh kerangka — sesuaikan nama State/Flow dengan BookingViewModel.kt milikmu
    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {

                // 1. State data awal formulir (detail perangkat)
                launch {
                    viewModel.formInitState.collect { state ->
                        val b = _binding ?: return@collect
                        when (state) {
                            is BookingFormInitState.Loading -> {
                                b.progressBar.visibility = View.VISIBLE
                                b.btnConfirmBooking.isEnabled = false
                            }
                            is BookingFormInitState.Ready -> {
                                val isSubmitting = viewModel.actionState.value is BookingActionState.Loading
                                b.progressBar.visibility = if (isSubmitting) View.VISIBLE else View.GONE
                                b.btnConfirmBooking.isEnabled = !isSubmitting

                                currentDevice = state.device
                                b.tvDeviceTitle.text = state.device.name

                                val firstRate = state.device
                                    .getRateAt(selectedHour, selectedMinute)?.pricePerHour ?: 0
                                b.tvDeviceRate.text = if (firstRate > 0) {
                                    "Tarif: ${firstRate.toRupiah()} / jam"
                                } else {
                                    "Tarif belum diatur"
                                }

                                // Hitung estimasi & DP lalu otomatis render QRIS dinamis
                                recalculatePriceAndDp()
                            }
                            is BookingFormInitState.Error -> {
                                b.progressBar.visibility = View.GONE
                                b.btnConfirmBooking.isEnabled = false
                                context?.let {
                                    Toast.makeText(it, state.message, Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }
                }

                // 2. State hasil pengajuan booking & upload bukti DP
                launch {
                    viewModel.actionState.collect { state ->
                        val b = _binding ?: return@collect
                        when (state) {
                            is BookingActionState.Idle -> Unit
                            is BookingActionState.Loading -> {
                                b.progressBar.visibility = View.VISIBLE
                                b.btnConfirmBooking.isEnabled = false
                            }
                            is BookingActionState.Success -> {
                                b.progressBar.visibility = View.GONE
                                b.btnConfirmBooking.isEnabled = true
                                context?.let {
                                    Toast.makeText(it, state.message, Toast.LENGTH_LONG).show()
                                }
                                viewModel.resetActionState()
                                parentFragmentManager.popBackStack()
                            }
                            is BookingActionState.Error -> {
                                b.progressBar.visibility = View.GONE
                                b.btnConfirmBooking.isEnabled = true
                                context?.let {
                                    Toast.makeText(it, state.message, Toast.LENGTH_LONG).show()
                                }
                                viewModel.resetActionState()
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        qrisRenderJob?.cancel()
        _binding = null
    }

    companion object {
        fun newInstance(
            deviceId: String,
            deviceName: String? = null,
            pricePerHour: Double? = null,
            usageDate: String? = null,
            startHour: Int? = null
        ): CustomerBookingFragment {
            val fragment = CustomerBookingFragment()
            val args = Bundle().apply {
                putString("EXTRA_DEVICE_ID", deviceId)
                if (deviceName != null) putString("EXTRA_DEVICE_NAME", deviceName)
                if (pricePerHour != null) putDouble("EXTRA_PRICE_PER_HOUR", pricePerHour)
                if (!usageDate.isNullOrBlank()) putString("EXTRA_USAGE_DATE", usageDate)
                if (startHour != null) putInt("EXTRA_START_HOUR", startHour)
            }
            fragment.arguments = args
            return fragment
        }
    }
}