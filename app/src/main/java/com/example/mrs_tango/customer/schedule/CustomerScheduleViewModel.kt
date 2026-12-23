package com.example.mrs_tango.customer.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mrs_tango.core.data.model.ScheduleBoardData
import com.example.mrs_tango.core.data.model.ScheduleFilterState
import com.example.mrs_tango.core.data.model.ScheduleTimeRow
import com.example.mrs_tango.core.data.repository.ScheduleRepository
import com.example.mrs_tango.core.utils.Result
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

sealed class ScheduleUiState {
    object Loading : ScheduleUiState()
    data class Success(val board: ScheduleBoardData) : ScheduleUiState()
    data class Error(val message: String) : ScheduleUiState()
}

class CustomerScheduleViewModel(
    private val repository: ScheduleRepository = ScheduleRepository()
) : ViewModel() {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private var rawBoard: ScheduleBoardData? = null

    private val _selectedDate = MutableStateFlow(dateFormat.format(Calendar.getInstance().time))
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    private val _filterState = MutableStateFlow(ScheduleFilterState())
    val filterState: StateFlow<ScheduleFilterState> = _filterState.asStateFlow()

    private val _state = MutableStateFlow<ScheduleUiState>(ScheduleUiState.Loading)
    val state: StateFlow<ScheduleUiState> = _state.asStateFlow()

    fun loadSchedule(date: String = _selectedDate.value) {
        val today = dateFormat.format(Calendar.getInstance().time)
        // Jaga agar tanggal tidak pernah mundur ke hari sebelumnya
        val safeDate = if (date < today) today else date
        _selectedDate.value = safeDate

        viewModelScope.launch {
            _state.value = ScheduleUiState.Loading
            when (val res = repository.getScheduleBoard(safeDate)) {
                is Result.Success -> {
                    rawBoard = res.data
                    applyFilterAndEmit()
                }
                is Result.Error -> _state.value = ScheduleUiState.Error(res.message)
                else -> {}
            }
        }
    }

    fun setSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(searchQuery = query.trim())
        applyFilterAndEmit()
    }

    fun applyFilters(
        consoleType: String?,
        status: String?,
        minPrice: Int?,
        maxPrice: Int?
    ) {
        _filterState.value = _filterState.value.copy(
            consoleType = consoleType?.takeIf { it.isNotBlank() },
            status = status?.takeIf { it.isNotBlank() },
            minPrice = minPrice,
            maxPrice = maxPrice
        )
        applyFilterAndEmit()
    }

    fun resetFilters() {
        _filterState.value = _filterState.value.copy(
            consoleType = null,
            status = null,
            minPrice = null,
            maxPrice = null
        )
        applyFilterAndEmit()
    }

    /** Daftar tipe konsol unik langsung dari database untuk dialog filter */
    fun getAvailableConsoleTypes(): List<String> {
        return rawBoard?.devices
            ?.map { it.consolType.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinctBy { it.lowercase() }
            ?.sortedBy { it.lowercase() }
            .orEmpty()
    }

    /** Rentang harga aktif termurah–termahal dari database untuk hint dialog filter */
    fun getActivePriceBounds(): Pair<Int, Int>? {
        val prices = rawBoard?.devices
            ?.map { it.getActiveHourlyRate() }
            ?.filter { it > 0 }
            .orEmpty()
        if (prices.isEmpty()) return null
        return prices.min() to prices.max()
    }

    private fun applyFilterAndEmit() {
        val board = rawBoard ?: return
        val filter = _filterState.value
        val query = filter.searchQuery

        val filteredDevices = board.devices.filter { device ->
            val matchQuery = if (query.isBlank()) {
                true
            } else {
                device.name.contains(query, ignoreCase = true) ||
                        device.consolType.contains(query, ignoreCase = true) ||
                        device.status.contains(query, ignoreCase = true) ||
                        device.statusLabelId().contains(query, ignoreCase = true)
            }

            val matchConsole = filter.consoleType == null ||
                    device.consolType.equals(filter.consoleType, ignoreCase = true)

            val matchStatus = filter.status == null ||
                    device.status.equals(filter.status, ignoreCase = true)

            val activeRate = device.getActiveHourlyRate()
            val matchMinPrice = filter.minPrice == null || activeRate >= filter.minPrice
            val matchMaxPrice = filter.maxPrice == null || activeRate <= filter.maxPrice

            matchQuery && matchConsole && matchStatus && matchMinPrice && matchMaxPrice
        }

        val allowedIds = filteredDevices.map { it.id }.toSet()
        val filteredRows = board.rows.map { row ->
            ScheduleTimeRow(
                hour = row.hour,
                timeLabel = row.timeLabel,
                cells = row.cells.filter { it.device.id in allowedIds }
            )
        }

        _state.value = ScheduleUiState.Success(
            ScheduleBoardData(
                date = board.date,
                devices = filteredDevices,
                rows = filteredRows
            )
        )
    }
}