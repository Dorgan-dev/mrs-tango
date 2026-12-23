package com.example.mrs_tango.customer.schedule

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Build
import androidx.core.content.ContextCompat
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.res.ResourcesCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.mrs_tango.R
import com.example.mrs_tango.core.base.BaseDrawerActivity
import com.example.mrs_tango.core.data.model.ScheduleCell
import com.example.mrs_tango.core.data.model.ScheduleDeviceRow
import com.example.mrs_tango.core.ui.device.DeviceDetailBottomSheet
import com.example.mrs_tango.core.utils.toRupiah
import com.example.mrs_tango.customer.booking.CustomerBookingFragment
import com.example.mrs_tango.databinding.FragmentCustomerScheduleBinding
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class CustomerScheduleFragment : Fragment() {

    private var _binding: FragmentCustomerScheduleBinding? = null
    private val binding get() = _binding!!

    private val viewModel: CustomerScheduleViewModel by viewModels()
    private lateinit var timeAdapter: CustomerTimeColumnAdapter
    private lateinit var gridAdapter: CustomerStatusGridAdapter

    private var isSyncingScroll = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCustomerScheduleBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val baseActivity = activity as? BaseDrawerActivity
        baseActivity?.unlockDrawer()
        binding.iconMenu.setOnClickListener { baseActivity?.openDrawer() }

        setupRecyclerViews()
        setupControls()
        observeViewModel()
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadSchedule()
    }

    private fun setupRecyclerViews() {
        timeAdapter = CustomerTimeColumnAdapter()
        gridAdapter = CustomerStatusGridAdapter { emptyCell ->
            openBookingFromSlot(emptyCell)
        }

        binding.rvTimeColumn.layoutManager = LinearLayoutManager(requireContext())
        binding.rvTimeColumn.adapter = timeAdapter

        binding.rvStatusGrid.layoutManager = LinearLayoutManager(requireContext())
        binding.rvStatusGrid.adapter = gridAdapter

        binding.rvTimeColumn.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (!isSyncingScroll && dy != 0) {
                    isSyncingScroll = true
                    binding.rvStatusGrid.scrollBy(0, dy)
                    isSyncingScroll = false
                }
            }
        })
        binding.rvStatusGrid.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (!isSyncingScroll && dy != 0) {
                    isSyncingScroll = true
                    binding.rvTimeColumn.scrollBy(0, dy)
                    isSyncingScroll = false
                }
            }
        })
    }

    private fun setupControls() {
        binding.etSearchSchedule.doAfterTextChanged { text ->
            viewModel.setSearchQuery(text?.toString().orEmpty())
        }

        binding.btnPickDate.setOnClickListener { showDatePicker() }
        binding.tvSelectedDate.setOnClickListener { showDatePicker() }

        binding.btnFilterSchedule.setOnClickListener { showFilterDialog() }
        binding.tvActiveFilterBadge.setOnClickListener { viewModel.resetFilters() }
    }

    private fun showDatePicker() {
        val constraintsBuilder = CalendarConstraints.Builder()
            .setValidator(DateValidatorPointForward.now())

        val datePickerBuilder = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Pilih Tanggal Jadwal")
            .setCalendarConstraints(constraintsBuilder.build())

        val currentDateStr = viewModel.selectedDate.value
        if (currentDateStr.isNotBlank()) {
            try {
                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                sdf.parse(currentDateStr)?.time?.let { selection ->
                    datePickerBuilder.setSelection(selection)
                }
            } catch (_: Exception) {
            }
        }

        val datePicker = datePickerBuilder.build()

        datePicker.addOnPositiveButtonClickListener { selection ->
            val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            formatter.timeZone = TimeZone.getTimeZone("UTC")
            val picked = formatter.format(Date(selection))
            viewModel.loadSchedule(picked)
        }

        datePicker.show(parentFragmentManager, "DATE_PICKER")
    }

    private fun showFilterDialog() {
        val ctx = requireContext()
        val current = viewModel.filterState.value
        val consoleTypes = viewModel.getAvailableConsoleTypes()
        val priceBounds = viewModel.getActivePriceBounds()

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpToPx(20), dpToPx(12), dpToPx(20), dpToPx(8))
        }

        // 1. Filter Tipe Konsol (dinamis dari DB)
        root.addView(buildSectionTitle("Tipe Konsol"))
        val cgConsole = ChipGroup(ctx).apply { isSingleSelection = true }
        var selectedConsole: String? = current.consoleType

        cgConsole.addView(buildFilterChip("Semua", selectedConsole == null) {
            selectedConsole = null
        })
        consoleTypes.forEach { type ->
            val checked = selectedConsole.equals(type, ignoreCase = true)
            cgConsole.addView(buildFilterChip(type, checked) {
                selectedConsole = type
            })
        }
        root.addView(cgConsole)

        // 2. Filter Status Perangkat
        root.addView(buildSectionTitle("Status Perangkat Saat Ini", topMarginDp = 14))
        val cgStatus = ChipGroup(ctx).apply { isSingleSelection = true }
        var selectedStatus: String? = current.status

        val statusOptions = listOf(
            null to "Semua",
            "available" to "Tersedia",
            "in_use" to "Dipakai",
            "booked" to "Dibooking",
            "maintenance" to "Perbaikan"
        )
        statusOptions.forEach { (value, label) ->
            val checked = selectedStatus.equals(value, ignoreCase = true) ||
                    (selectedStatus == null && value == null)
            cgStatus.addView(buildFilterChip(label, checked) {
                selectedStatus = value
            })
        }
        root.addView(cgStatus)

        // 3. Filter Range Harga PS yang Aktif Saat Ini
        root.addView(buildSectionTitle("Range Harga Aktif (/jam)", topMarginDp = 14))
        priceBounds?.let { (minB, maxB) ->
            root.addView(
                TextView(ctx).apply {
                    text = "Tarif aktif saat ini: ${minB.toRupiah()} - ${maxB.toRupiah()}"
                    textSize = 11.5f
                    setTextColor(Color.parseColor("#616161"))
                    setPadding(0, 0, 0, dpToPx(6))
                }
            )
        }

        val priceRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val etMin = EditText(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            hint = "Min (Rp)"
            inputType = InputType.TYPE_CLASS_NUMBER
            current.minPrice?.let { setText(it.toString()) }
        }
        val tvDash = TextView(ctx).apply {
            text = "  -  "
            textSize = 14f
        }
        val etMax = EditText(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            hint = "Max (Rp)"
            inputType = InputType.TYPE_CLASS_NUMBER
            current.maxPrice?.let { setText(it.toString()) }
        }
        priceRow.addView(etMin)
        priceRow.addView(tvDash)
        priceRow.addView(etMax)
        root.addView(priceRow)

        val scroll = ScrollView(ctx).apply { addView(root) }

        MaterialAlertDialogBuilder(ctx)
            .setTitle("Filter Jadwal Perangkat")
            .setView(scroll)
            .setNeutralButton("Reset") { _, _ ->
                viewModel.resetFilters()
            }
            .setNegativeButton("Batal", null)
            .setPositiveButton("Terapkan") { _, _ ->
                val minVal = etMin.text.toString().trim().toIntOrNull()
                val maxVal = etMax.text.toString().trim().toIntOrNull()
                if (minVal != null && maxVal != null && minVal > maxVal) {
                    Toast.makeText(ctx, "Harga minimum tidak boleh melebihi maksimum", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                viewModel.applyFilters(
                    consoleType = selectedConsole,
                    status = selectedStatus,
                    minPrice = minVal,
                    maxPrice = maxVal
                )
            }
            .show()
    }

    private fun buildSectionTitle(title: String, topMarginDp: Int = 0): TextView {
        return TextView(requireContext()).apply {
            text = title
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#1B5E20"))
            setPadding(0, dpToPx(topMarginDp), 0, dpToPx(4))
        }
    }

    private fun buildFilterChip(label: String, checked: Boolean, onSelected: () -> Unit): Chip {
        return Chip(requireContext()).apply {
            text = label
            isCheckable = true
            isChecked = checked
            setOnClickListener { onSelected() }
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.selectedDate.collect { dateStr ->
                        binding.tvSelectedDate.text = "Tanggal: ${formatReadableDate(dateStr)}"
                    }
                }
                launch {
                    viewModel.filterState.collect { filter ->
                        val active = filter.hasActiveFilters()
                        binding.tvActiveFilterBadge.visibility = if (active) View.VISIBLE else View.GONE
                        val tintColor = if (active) Color.parseColor("#E8F5E9") else Color.TRANSPARENT
                        binding.btnFilterSchedule.backgroundTintList = ColorStateList.valueOf(tintColor)
                    }
                }
                launch {
                    viewModel.state.collect { state ->
                        when (state) {
                            is ScheduleUiState.Loading -> binding.progressBar.visibility = View.VISIBLE
                            is ScheduleUiState.Success -> {
                                binding.progressBar.visibility = View.GONE
                                renderUnitHeaders(state.board.devices)
                                timeAdapter.submitList(state.board.rows.map { it.timeLabel })
                                gridAdapter.submitList(state.board.rows)
                            }
                            is ScheduleUiState.Error -> {
                                binding.progressBar.visibility = View.GONE
                                Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            }
        }
    }

    /** Header kolom unit dengan warna latar & teks sesuai status perangkat saat ini */
    private fun renderUnitHeaders(devices: List<ScheduleDeviceRow>) {
        val container = binding.headerUnitsContainer
        val ctx = requireContext()
        val cellWidthPx = dpToPx(95)
        val font = ResourcesCompat.getFont(ctx, R.font.commissioner_regular)

        // Ambil resource ID efek ripple bawaan Android
        val outValue = TypedValue()
        ctx.theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)

        container.removeAllViews()
        devices.forEach { device ->
            val (bgHex, textHex, borderHex) = when (device.status.lowercase()) {
                "available" -> Triple("#E8F5E9", "#1B5E20", "#A5D6A7")
                "booked" -> Triple("#FFF3E0", "#E65100", "#FFCC80")
                "in_use" -> Triple("#E3F2FD", "#1565C0", "#90CAF9")
                "maintenance" -> Triple("#FFEBEE", "#C62828", "#EF9A9A")
                else -> Triple("#ECEFF1", "#455A64", "#CFD8DC")
            }

            val headerBg = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                setStroke(dpToPx(1), Color.parseColor(borderHex))
            }

            val activeRate = device.getActiveHourlyRate()
            val rateLine = if (activeRate > 0) "\n${activeRate.toRupiah()}/j" else ""

            val tv = TextView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(
                    cellWidthPx,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                background = headerBg
                // Efek ripple saat ditekan (API 23+)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    foreground = ContextCompat.getDrawable(ctx, outValue.resourceId)
                }
                gravity = Gravity.CENTER
                setPadding(dpToPx(4), dpToPx(4), dpToPx(4), dpToPx(4))
                textSize = 11f
                setTextColor(Color.parseColor(textHex))
                typeface = Typeface.create(font, Typeface.BOLD)
                // Tambahkan simbol kecil "ⓘ" agar customer tahu header bisa diklik
                text = "${device.consolType} ⓘ\n${device.name}$rateLine"

                isClickable = true
                isFocusable = true
                setOnClickListener {
                    openDeviceDetail(device)
                }
            }
            container.addView(tv)
        }
    }

    private fun openDeviceDetail(device: ScheduleDeviceRow) {
        val detailSheet = DeviceDetailBottomSheet.newInstance(
            deviceId = device.id,
            isStaffMode = false
        )
        detailSheet.onPrimaryActionClick = { detail ->
            detailSheet.dismiss()
            val bookingFragment = CustomerBookingFragment.newInstance(
                deviceId = detail.id,
                deviceName = detail.name,
                usageDate = viewModel.selectedDate.value
            )
            val containerId = (requireView().parent as? ViewGroup)?.id ?: android.R.id.content
            parentFragmentManager.beginTransaction()
                .replace(containerId, bookingFragment)
                .addToBackStack("BookingFromDeviceDetail")
                .commit()
        }
        detailSheet.show(parentFragmentManager, "ScheduleDeviceDetail")
    }

    private fun openBookingFromSlot(cell: ScheduleCell) {
        val bookingFragment = CustomerBookingFragment.newInstance(
            deviceId = cell.device.id,
            deviceName = cell.device.name,
            usageDate = viewModel.selectedDate.value,
            startHour = cell.hour
        )
        val containerId = (requireView().parent as? ViewGroup)?.id ?: android.R.id.content
        parentFragmentManager.beginTransaction()
            .replace(containerId, bookingFragment)
            .addToBackStack("BookingFromSchedule")
            .commit()
    }

    private fun formatReadableDate(dateStr: String): String {
        return try {
            val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val outFmt = SimpleDateFormat("EEE, dd MMM yyyy", Locale("id", "ID"))
            val parsed = inFmt.parse(dateStr) ?: return dateStr
            outFmt.format(parsed)
        } catch (_: Exception) {
            dateStr
        }
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, dp.toFloat(), resources.displayMetrics
        ).toInt()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}