package com.example.mrs_tango.cashier.device

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mrs_tango.core.data.model.CashierDeviceItem
import com.example.mrs_tango.core.data.repository.CashierDeviceRepository
import com.example.mrs_tango.core.utils.Result
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class CashierDeviceState {
    object Loading : CashierDeviceState()
    data class Success(val devices: List<CashierDeviceItem>) : CashierDeviceState()
    data class Error(val message: String) : CashierDeviceState()
}

class CashierDeviceViewModel(
    private val repository: CashierDeviceRepository = CashierDeviceRepository()
) : ViewModel() {

    private val _state = MutableStateFlow<CashierDeviceState>(CashierDeviceState.Loading)
    val state: StateFlow<CashierDeviceState> = _state.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private var devicesCache: List<CashierDeviceItem> = emptyList()
    private var activeFilter: String = "ALL" // ALL, AVAILABLE, MAINTENANCE, BUSY

    fun loadDevices() {
        viewModelScope.launch {
            _state.value = CashierDeviceState.Loading
            when (val res = repository.getAllDevices()) {
                is Result.Success -> {
                    devicesCache = res.data
                    applyFilter(activeFilter)
                }
                is Result.Error -> {
                    _state.value = CashierDeviceState.Error(res.message)
                    _toastMessage.emit("Error: ${res.message}")
                }

                else -> {}
            }
        }
    }

    fun applyFilter(filter: String) {
        activeFilter = filter
        val filtered = when (filter) {
            "AVAILABLE" -> devicesCache.filter { it.status.equals("available", true) }
            "MAINTENANCE" -> devicesCache.filter { it.status.equals("maintenance", true) }
            "BUSY" -> devicesCache.filter {
                it.status.equals("in_use", true) || it.status.equals("booked", true)
            }
            else -> devicesCache
        }
        _state.value = CashierDeviceState.Success(filtered)
    }

    fun toggleMaintenanceStatus(
        device: CashierDeviceItem,
        cashierId: String,
        note: String?
    ) {
        if (cashierId.isBlank()) {
            viewModelScope.launch {
                _toastMessage.emit("Sesi kasir tidak valid, silakan login ulang")
            }
            return
        }

        val targetStatus = if (device.status.equals("maintenance", true)) {
            "available"
        } else {
            "maintenance"
        }

        viewModelScope.launch {
            when (val res = repository.updateStatusByCashier(
                deviceId = device.id,
                fromStatus = device.status,
                toStatus = targetStatus,
                cashierId = cashierId,
                note = note
            )) {
                is Result.Success -> {
                    val pesan = if (targetStatus == "maintenance") {
                        "${device.name} ditandai Perbaikan"
                    } else {
                        "${device.name} kembali Tersedia"
                    }
                    _toastMessage.emit(pesan)
                    loadDevices()
                }
                is Result.Error -> {
                    _toastMessage.emit(res.message)
                    loadDevices() // Sinkronkan ulang status terbaru dari DB
                }

                else -> {}
            }
        }
    }
}