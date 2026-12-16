package com.example.mrs_tango.cashier.booking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mrs_tango.core.data.model.CashierBookingItem
import com.example.mrs_tango.core.data.repository.CashierBookingRepository
import com.example.mrs_tango.core.utils.Result
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class CashierBookingState {
    object Loading : CashierBookingState()
    data class Success(val bookings: List<CashierBookingItem>) : CashierBookingState()
    data class Error(val message: String) : CashierBookingState()
}

class CashierBookingViewModel(
    private val repository: CashierBookingRepository = CashierBookingRepository()
) : ViewModel() {

    private val _state = MutableStateFlow<CashierBookingState>(CashierBookingState.Loading)
    val state: StateFlow<CashierBookingState> = _state.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private var bookingsCache: List<CashierBookingItem> = emptyList()
    private var activeFilter: String = "PENDING" // "PENDING", "CONFIRMED", "HISTORY"

    fun loadBookings() {
        viewModelScope.launch {
            _state.value = CashierBookingState.Loading
            when (val res = repository.getAllBookings()) {
                is Result.Success -> {
                    bookingsCache = res.data
                    applyFilter(activeFilter)
                }
                is Result.Error -> {
                    _state.value = CashierBookingState.Error(res.message)
                    _toastMessage.emit("Error: ${res.message}")
                }

                else -> {}
            }
        }
    }

    fun applyFilter(filter: String) {
        activeFilter = filter
        val filtered = when (filter) {
            "PENDING" -> bookingsCache.filter { it.status.equals("pending", true) }
            "CONFIRMED" -> bookingsCache.filter { it.status.equals("confirmed", true) }
            else -> bookingsCache.filter {
                !it.status.equals("pending", true) && !it.status.equals("confirmed", true)
            }
        }
        _state.value = CashierBookingState.Success(filtered)
    }

    fun confirmBooking(item: CashierBookingItem, cashierId: String) {
        if (cashierId.isBlank()) {
            viewModelScope.launch { _toastMessage.emit("Sesi kasir tidak valid, silakan login ulang") }
            return
        }
        viewModelScope.launch {
            when (val res = repository.confirmBooking(
                bookingId = item.id,
                deviceId = item.deviceId,
                oldDeviceStatus = item.device?.status ?: "available",
                cashierId = cashierId
            )) {
                is Result.Success -> {
                    _toastMessage.emit("Booking berhasil dikonfirmasi")
                    loadBookings()
                }
                is Result.Error -> _toastMessage.emit("Gagal konfirmasi: ${res.message}")
                else -> {}
            }
        }
    }

    fun rejectBooking(item: CashierBookingItem, cashierId: String, reason: String) {
        if (cashierId.isBlank()) {
            viewModelScope.launch { _toastMessage.emit("Sesi kasir tidak valid, silakan login ulang") }
            return
        }
        viewModelScope.launch {
            when (val res = repository.rejectBooking(
                bookingId = item.id,
                deviceId = item.deviceId,
                oldDeviceStatus = item.device?.status ?: "available",
                cashierId = cashierId,
                reason = reason
            )) {
                is Result.Success -> {
                    _toastMessage.emit("Booking ditolak")
                    loadBookings()
                }
                is Result.Error -> _toastMessage.emit("Gagal menolak booking: ${res.message}")
                else -> {}
            }
        }
    }

    fun submitRefund(
        bookingId: String,
        cashierId: String,
        amount: Int,
        method: String,
        reason: String
    ) {
        if (amount <= 0) {
            viewModelScope.launch { _toastMessage.emit("Nominal refund harus lebih dari 0") }
            return
        }
        viewModelScope.launch {
            when (val res = repository.createRefund(bookingId, cashierId, amount, method, reason)) {
                is Result.Success -> {
                    _toastMessage.emit("Pengembalian dana berhasil dicatat")
                    loadBookings()
                }
                is Result.Error -> _toastMessage.emit("Gagal catat refund: ${res.message}")
                else -> {}
            }
        }
    }
}