package com.example.mrs_tango.cashier.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mrs_tango.core.data.model.CashierBookingItem
import com.example.mrs_tango.core.data.model.CashierSessionItem
import com.example.mrs_tango.core.data.model.SessionDeviceWithRates
import com.example.mrs_tango.core.data.repository.CashierSessionRepository
import com.example.mrs_tango.core.utils.Result
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class CashierSessionUiData(
    val activeSessions: List<CashierSessionItem> = emptyList(),
    val readyBookings: List<CashierBookingItem> = emptyList(),
    val availableDevices: List<SessionDeviceWithRates> = emptyList()
)

sealed class CashierSessionState {
    object Loading : CashierSessionState()
    data class Success(val data: CashierSessionUiData) : CashierSessionState()
    data class Error(val message: String) : CashierSessionState()
}

class CashierSessionViewModel(
    private val repository: CashierSessionRepository = CashierSessionRepository()
) : ViewModel() {

    private val _state = MutableStateFlow<CashierSessionState>(CashierSessionState.Loading)
    val state: StateFlow<CashierSessionState> = _state.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private var cachedAvailableDevices: List<SessionDeviceWithRates> = emptyList()

    fun getAvailableDevices(): List<SessionDeviceWithRates> = cachedAvailableDevices

    fun loadAll() {
        viewModelScope.launch {
            _state.value = CashierSessionState.Loading

            val activeRes = repository.getActiveSessions()
            val bookingRes = repository.getConfirmedBookings()
            val deviceRes = repository.getAvailableDevicesWithRates()

            if (activeRes is Result.Error) {
                _state.value = CashierSessionState.Error(activeRes.message)
                _toastMessage.emit("Error: ${activeRes.message}")
                return@launch
            }

            val activeList = (activeRes as Result.Success).data
            val bookingList = if (bookingRes is Result.Success) bookingRes.data else emptyList()
            val deviceList = if (deviceRes is Result.Success) deviceRes.data else emptyList()
            cachedAvailableDevices = deviceList

            if (bookingRes is Result.Error) _toastMessage.emit("Info booking: ${bookingRes.message}")
            if (deviceRes is Result.Error) _toastMessage.emit("Info unit: ${deviceRes.message}")

            _state.value = CashierSessionState.Success(
                CashierSessionUiData(
                    activeSessions = activeList,
                    readyBookings = bookingList,
                    availableDevices = deviceList
                )
            )
        }
    }

    fun startFromBooking(booking: CashierBookingItem, cashierId: String) {
        if (cashierId.isBlank()) {
            viewModelScope.launch { _toastMessage.emit("Sesi kasir tidak valid, silakan login ulang") }
            return
        }
        viewModelScope.launch {
            when (val res = repository.startSessionFromBooking(booking, cashierId)) {
                is Result.Success -> {
                    _toastMessage.emit("Sesi dimulai untuk ${booking.device?.name ?: "Unit PS"}")
                    loadAll()
                }
                is Result.Error -> _toastMessage.emit("Gagal mulai sesi: ${res.message}")
                else -> {}
            }
        }
    }

    fun startWalkIn(
        device: SessionDeviceWithRates,
        sessionType: String,
        durationHours: Int,
        cashierId: String
    ) {
        if (cashierId.isBlank()) {
            viewModelScope.launch { _toastMessage.emit("Sesi kasir tidak valid, silakan login ulang") }
            return
        }
        viewModelScope.launch {
            when (val res = repository.startWalkInSession(device, sessionType, durationHours, cashierId)) {
                is Result.Success -> {
                    _toastMessage.emit("Sesi Walk-In dimulai di ${device.name}")
                    loadAll()
                }
                is Result.Error -> _toastMessage.emit("Gagal mulai walk-in: ${res.message}")
                else -> {}
            }
        }
    }

    fun extendSession(session: CashierSessionItem, extraHours: Int) {
        viewModelScope.launch {
            when (val res = repository.extendPerHourSession(session, extraHours)) {
                is Result.Success -> {
                    _toastMessage.emit("Durasi ditambah $extraHours jam")
                    loadAll()
                }
                is Result.Error -> _toastMessage.emit("Gagal tambah durasi: ${res.message}")
                else -> {}
            }
        }
    }

    fun cancelSession(session: CashierSessionItem, cashierId: String) {
        viewModelScope.launch {
            when (val res = repository.cancelActiveSession(session, cashierId)) {
                is Result.Success -> {
                    _toastMessage.emit("Sesi dibatalkan, unit kembali tersedia")
                    loadAll()
                }
                is Result.Error -> _toastMessage.emit("Gagal batal sesi: ${res.message}")
                else -> {}
            }
        }
    }
}