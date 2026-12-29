package com.example.mrs_tango.customer.booking

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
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
import com.example.mrs_tango.core.utils.BookingTimeValidationResult
import com.example.mrs_tango.core.utils.ImageCompressor
import com.example.mrs_tango.core.utils.QrisDynamicGenerator
import com.example.mrs_tango.core.utils.Result
import com.example.mrs_tango.core.utils.StoreOperatingHoursValidator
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

    private var deviceId = ""
    private var currentDevice: DeviceDetailsModel? = null
    private var currentSettings: StoreSettingsForm? = null
    private var qrisRenderJob: Job? = null

    private var selectedDate = ""
    private var selectedHour = 12
    private var selectedMinute = 0
    private var selectedDurationHours = 1
    private var selectedTimeType = "per_hour"
    private var selectedProofUri: Uri? = null
    private var calculatedEstimatedCost: Int? = null
    private var calculatedDpAmount = 0

    private val pickProofLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri ?: return@registerForActivityResult
        selectedProofUri = uri
        binding.ivDpProofPreview.load(uri) { crossfade(true) }
        binding.tvPickDpHint.text = "Ganti foto bukti transfer"
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = FragmentCustomerBookingBinding.inflate(inflater, container, false)
        .also { _binding = it }.root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        (activity as? BaseDrawerActivity)?.setToolbarBackMode("Form Booking")

        deviceId = arguments?.getString("EXTRA_DEVICE_ID").orEmpty()
        if (deviceId.isEmpty()) {
            toast("ID perangkat tidak ditemukan")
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
        val cal = Calendar.getInstance()
        selectedDate = arguments?.getString("EXTRA_USAGE_DATE")?.takeIf { it.isNotBlank() }
            ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        selectedHour = arguments?.getInt("EXTRA_START_HOUR", -1)
            ?.takeIf { it in 0..23 } ?: cal.get(Calendar.HOUR_OF_DAY)
        selectedMinute = 0

        binding.etUsageDate.setText(selectedDate)
        binding.etStartTime.setText(formatHm(selectedHour, selectedMinute))
        binding.tilDuration.editText?.setText(selectedDurationHours.toString())
    }

    private fun setupListeners() = with(binding) {
        etUsageDate.setOnClickListener { showDatePicker() }
        etStartTime.setOnClickListener { showTimePicker() }

        tilDuration.editText?.doAfterTextChanged {
            selectedDurationHours = it?.toString()?.toIntOrNull()?.takeIf { h -> h > 0 } ?: 1
            recalculatePriceAndDp()
        }

        rgBookingType.setOnCheckedChangeListener { _, checkedId ->
            selectedTimeType = if (checkedId == R.id.rbOpenBill) "free_play" else "per_hour"
            tilDuration.isVisible = selectedTimeType == "per_hour"
            recalculatePriceAndDp()
        }

        cardPickDpProof.setOnClickListener {
            pickProofLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        btnConfirmBooking.setOnClickListener { validateAndSubmit() }
    }

    private fun showDatePicker() {
        val utcSdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val builder = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Pilih Tanggal Bermain")
            .setCalendarConstraints(
                CalendarConstraints.Builder().setValidator(DateValidatorPointForward.now()).build()
            )
        runCatching { utcSdf.parse(selectedDate)?.time }.getOrNull()?.let { builder.setSelection(it) }

        builder.build().apply {
            addOnPositiveButtonClickListener { millis ->
                selectedDate = utcSdf.format(Date(millis))
                binding.etUsageDate.setText(selectedDate)
            }
        }.show(parentFragmentManager, "DATE_PICKER")
    }

    private fun showTimePicker() {
        MaterialTimePicker.Builder()
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setInputMode(MaterialTimePicker.INPUT_MODE_CLOCK)
            .setHour(selectedHour)
            .setMinute(selectedMinute)
            .setTitleText("Pilih Jam Bermain")
            .build()
            .apply {
                addOnPositiveButtonClickListener {
                    selectedHour = hour
                    selectedMinute = minute
                    binding.etStartTime.setText(formatHm(selectedHour, selectedMinute))
                    recalculatePriceAndDp()
                }
            }.show(parentFragmentManager, "TIME_PICKER")
    }

    @SuppressLint("SetTextI18n")
    private fun loadStoreSettings() {
        viewLifecycleOwner.lifecycleScope.launch {
            when (val res = settingsRepository.getSettings()) {
                is Result.Success -> {
                    currentSettings = res.data
                    validateAndDisplayOperatingHours()
                    renderDynamicQris()
                }
                is Result.Error -> _binding?.apply {
                    ivQrisCode.isVisible = false
                    tvStorePaymentTitle.text = "QRIS gagal dimuat: ${res.message}"
                }
                else -> Unit
            }
        }
    }

    @SuppressLint("SetTextI18n")
    private fun validateAndDisplayOperatingHours(): Boolean {
        val b = _binding ?: return false
        val config = currentSettings?.toOperatingHoursConfig() ?: return true
        val summary = StoreOperatingHoursValidator.buildScheduleSummary(config)
        val check = StoreOperatingHoursValidator.validateBookingSelection(
            config, selectedHour, selectedMinute, selectedTimeType, selectedDurationHours
        )
        val canSubmit = currentDevice != null && viewModel.actionState.value !is BookingActionState.Loading

        return when (check) {
            is BookingTimeValidationResult.Valid -> {
                b.tvOperatingHoursInfo.text = summary
                b.tvOperatingHoursInfo.setBackgroundColor(Color.parseColor("#E8F5E9"))
                b.tvOperatingHoursInfo.setTextColor(requireContext().getColor(R.color.dark_green))
                b.tilDuration.error = null
                b.btnConfirmBooking.isEnabled = canSubmit
                true
            }
            is BookingTimeValidationResult.Invalid -> {
                b.tvOperatingHoursInfo.text = "$summary\n⚠ ${check.reason}"
                b.tvOperatingHoursInfo.setBackgroundColor(Color.parseColor("#FFEBEE"))
                b.tvOperatingHoursInfo.setTextColor(Color.parseColor("#C62828"))
                b.tilDuration.error = check.reason.takeIf {
                    selectedTimeType == "per_hour" && it.startsWith("Durasi")
                }
                b.btnConfirmBooking.isEnabled = false
                false
            }
        }
    }

    @SuppressLint("SetTextI18n")
    private fun recalculatePriceAndDp() {
        validateAndDisplayOperatingHours()
        val device = currentDevice ?: return

        with(binding) {
            if (selectedTimeType == "per_hour") {
                val total = device.calculateTotalCost(selectedHour, selectedMinute, selectedDurationHours)
                val dp = total / 2
                calculatedEstimatedCost = total
                calculatedDpAmount = dp

                tvEndTimeInfo.text = "Perkiraan Selesai: ${formatHm((selectedHour + selectedDurationHours) % 24, selectedMinute)}"
                tvEstimatedCost.text = "Estimasi Biaya: ${total.toRupiah()}"
                tvEstimatedTotal.text = "Estimasi Total ($selectedDurationHours Jam): ${total.toRupiah()}"
                tvDpRequired.text = "Wajib DP (50%): ${dp.toRupiah()}"
            } else {
                val firstRate = device.getRateAt(selectedHour, selectedMinute)?.pricePerHour ?: 0
                calculatedEstimatedCost = null
                calculatedDpAmount = firstRate

                tvEndTimeInfo.text = "Perkiraan Selesai: Fleksibel (Open Bill)"
                tvEstimatedCost.text = "Tarif Jam Pertama: ${firstRate.toRupiah()}"
                tvEstimatedTotal.text = "Estimasi Total: Dihitung saat selesai (Open Bill)"
                tvDpRequired.text = "Wajib DP (Tarif 1 Jam): ${firstRate.toRupiah()}"
            }
        }
        renderDynamicQris()
    }

    @SuppressLint("SetTextI18n")
    private fun renderDynamicQris() {
        val b = _binding ?: return
        val amount = calculatedDpAmount
        val settings = currentSettings

        qrisRenderJob?.cancel()
        if (amount <= 0 || settings == null) {
            b.ivQrisCode.isVisible = false
            b.tvStorePaymentTitle.text =
                if (amount <= 0) "Menunggu perhitungan nominal DP..." else "Memuat QRIS toko..."
            return
        }

        val merchant = QrisDynamicGenerator.resolveMerchantName(settings)
        when (val res = QrisDynamicGenerator.buildDynamicPayload(settings.qrisPayload, amount, merchant)) {
            is Result.Success -> {
                val label = res.data.appliedMerchantName.ifEmpty { "QRIS Toko" }
                b.tvStorePaymentTitle.text = "Scan QRIS — $label (${amount.toRupiah()})"

                qrisRenderJob = viewLifecycleOwner.lifecycleScope.launch {
                    val bitmap = withContext(Dispatchers.Default) {
                        QrisDynamicGenerator.generateQrBitmap(res.data.payload, sizePx = 560)
                    }
                    _binding?.ivQrisCode?.apply {
                        isVisible = bitmap != null
                        if (bitmap != null) setImageBitmap(bitmap) else toast("Gagal merender gambar QRIS")
                    }
                }
            }
            is Result.Error -> {
                b.ivQrisCode.isVisible = false
                b.tvStorePaymentTitle.text = "QRIS belum siap: ${res.message}"
            }
            else -> Unit
        }
    }

    private fun validateAndSubmit() {
        val customerId = requireContext().getSharedPreferences("user_pref", Context.MODE_PRIVATE)
            .getString("user_id", "").orEmpty()

        when {
            currentSettings == null -> return toast("Sedang memuat jam operasional toko, coba lagi.")
            !validateAndDisplayOperatingHours() -> return toast("Jam atau durasi booking di luar batas operasional toko.", true)
            customerId.isEmpty() -> return toast("Silakan login ulang terlebih dahulu")
            selectedDate.isEmpty() -> return toast("Pilih tanggal bermain terlebih dahulu")
        }

        if (selectedTimeType == "per_hour") {
            val rawDuration = binding.tilDuration.editText?.text?.toString()?.toIntOrNull() ?: 0
            if (rawDuration <= 0) {
                binding.tilDuration.error = "Durasi minimal 1 jam"
                return
            }
            binding.tilDuration.error = null
        }

        val proofUri = selectedProofUri ?: return toast("Unggah foto bukti transfer DP terlebih dahulu")
        val compressedBytes = ImageCompressor.compressUri(requireContext(), proofUri, maxDimension = 1024, quality = 75)
            ?: return toast("Gagal memproses gambar bukti transfer")

        val isPerHour = selectedTimeType == "per_hour"
        val expiresAt = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { add(Calendar.MINUTE, 15) }
            .let {
                SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
                    .apply { timeZone = TimeZone.getTimeZone("UTC") }.format(it.time)
            }

        viewModel.submitBooking(
            BookingModel(
                deviceId = deviceId,
                customerId = customerId,
                usageDate = selectedDate,
                startTime = "${formatHm(selectedHour, selectedMinute)}:00",
                timeType = selectedTimeType,
                endTime = if (isPerHour) "${formatHm((selectedHour + selectedDurationHours) % 24, selectedMinute)}:00" else null,
                durationMinutes = if (isPerHour) selectedDurationHours * 60 else null,
                estimatedCost = calculatedEstimatedCost,
                dpAmount = calculatedDpAmount,
                status = "pending",
                expiresAt = expiresAt
            ),
            compressedBytes
        )
    }

    @SuppressLint("SetTextI18n")
    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.formInitState.collect { state ->
                        val b = _binding ?: return@collect
                        when (state) {
                            is BookingFormInitState.Loading -> {
                                b.progressBar.isVisible = true
                                b.btnConfirmBooking.isEnabled = false
                            }
                            is BookingFormInitState.Ready -> {
                                b.progressBar.isVisible = viewModel.actionState.value is BookingActionState.Loading
                                currentDevice = state.device
                                b.tvDeviceTitle.text = state.device.name
                                val rate = state.device.getRateAt(selectedHour, selectedMinute)?.pricePerHour ?: 0
                                b.tvDeviceRate.text = if (rate > 0) "Tarif: ${rate.toRupiah()} / jam" else "Tarif belum diatur"
                                recalculatePriceAndDp()
                            }
                            is BookingFormInitState.Error -> {
                                b.progressBar.isVisible = false
                                b.btnConfirmBooking.isEnabled = false
                                toast(state.message, true)
                            }
                        }
                    }
                }

                launch {
                    viewModel.actionState.collect { state ->
                        val b = _binding ?: return@collect
                        when (state) {
                            is BookingActionState.Idle -> Unit
                            is BookingActionState.Loading -> {
                                b.progressBar.isVisible = true
                                b.btnConfirmBooking.isEnabled = false
                            }
                            is BookingActionState.Success -> {
                                b.progressBar.isVisible = false
                                toast(state.message, true)
                                viewModel.resetActionState()
                                parentFragmentManager.popBackStack()
                            }
                            is BookingActionState.Error -> {
                                b.progressBar.isVisible = false
                                validateAndDisplayOperatingHours()
                                toast(state.message, true)
                                viewModel.resetActionState()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun formatHm(h: Int, m: Int) = String.format(Locale.US, "%02d:%02d", h, m)

    private fun toast(msg: String, long: Boolean = false) {
        context?.let { Toast.makeText(it, msg, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show() }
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
        ) = CustomerBookingFragment().apply {
            arguments = Bundle().apply {
                putString("EXTRA_DEVICE_ID", deviceId)
                deviceName?.let { putString("EXTRA_DEVICE_NAME", it) }
                pricePerHour?.let { putDouble("EXTRA_PRICE_PER_HOUR", it) }
                usageDate?.takeIf { it.isNotBlank() }?.let { putString("EXTRA_USAGE_DATE", it) }
                startHour?.let { putInt("EXTRA_START_HOUR", it) }
            }
        }
    }
}