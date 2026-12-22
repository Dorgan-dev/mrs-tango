package com.example.mrs_tango.cashier.transaction

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mrs_tango.core.data.model.CashierFnbMenuItem
import com.example.mrs_tango.core.data.model.CashierSessionItem
import com.example.mrs_tango.core.data.model.CashierTransactionDetail
import com.example.mrs_tango.core.data.model.CheckoutCartItem
import com.example.mrs_tango.core.data.model.StoreSettingsForm
import com.example.mrs_tango.core.data.repository.CashierTransactionRepository
import com.example.mrs_tango.core.data.repository.OwnerSettingsRepository
import com.example.mrs_tango.core.utils.Result
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class CashierTrxPeriod { TODAY, WEEK, ALL }

sealed class CashierTrxListState {
    object Loading : CashierTrxListState()
    data class Success(
        val transactions: List<CashierTransactionDetail>,
        val totalRevenue: Int
    ) : CashierTrxListState()

    data class Error(val message: String) : CashierTrxListState()
}

sealed class CheckoutSubmitState {
    object Idle : CheckoutSubmitState()
    object Loading : CheckoutSubmitState()
    data class Success(val invoiceNumber: String, val changeAmount: Int) : CheckoutSubmitState()
    data class Error(val message: String) : CheckoutSubmitState()
}

class CashierTransactionViewModel(
    private val repository: CashierTransactionRepository = CashierTransactionRepository(),
    private val settingsRepository: OwnerSettingsRepository = OwnerSettingsRepository()
) : ViewModel() {

    private val _trxListState = MutableStateFlow<CashierTrxListState>(CashierTrxListState.Loading)
    val trxListState: StateFlow<CashierTrxListState> = _trxListState.asStateFlow()

    private val _fnbMenuState = MutableStateFlow<List<CashierFnbMenuItem>>(emptyList())
    val fnbMenuState: StateFlow<List<CashierFnbMenuItem>> = _fnbMenuState.asStateFlow()

    private val _checkoutState = MutableStateFlow<CheckoutSubmitState>(CheckoutSubmitState.Idle)
    val checkoutState: StateFlow<CheckoutSubmitState> = _checkoutState.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val _storeSettings = MutableStateFlow<StoreSettingsForm?>(null)
    val storeSettings: StateFlow<StoreSettingsForm?> = _storeSettings.asStateFlow()

    fun loadFnbMenu() {
        viewModelScope.launch {
            when (val res = repository.getAvailableFnbItems()) {
                is Result.Success -> _fnbMenuState.value = res.data
                is Result.Error -> _toastMessage.emit("Gagal muat FnB: ${res.message}")
                else -> {}
            }
        }
    }

    fun submitCheckout(
        session: CashierSessionItem,
        cashierId: String,
        finalGamingTotal: Int,
        cartItems: List<CheckoutCartItem>,
        paymentMethod: String,
        amountPaid: Int
    ) {
        if (cashierId.isBlank()) {
            viewModelScope.launch { _toastMessage.emit("Sesi kasir tidak valid, silakan login ulang") }
            return
        }
        viewModelScope.launch {
            _checkoutState.value = CheckoutSubmitState.Loading
            when (val res = repository.processCheckout(
                session = session,
                cashierId = cashierId,
                finalGamingTotal = finalGamingTotal,
                cartItems = cartItems,
                paymentMethod = paymentMethod,
                amountPaid = amountPaid
            )) {
                is Result.Success -> {
                    _checkoutState.value = CheckoutSubmitState.Success(
                        invoiceNumber = res.data.invoiceNumber,
                        changeAmount = res.data.changeAmount
                    )
                }

                is Result.Error -> {
                    _checkoutState.value = CheckoutSubmitState.Error(res.message)
                    _toastMessage.emit("Checkout gagal: ${res.message}")
                }

                else -> {}
            }
        }
    }

    fun loadStoreSettings() {
        viewModelScope.launch {
            when (val res = settingsRepository.getSettings()) {
                is Result.Success -> _storeSettings.value = res.data
                is Result.Error -> _toastMessage.emit("Gagal memuat pengaturan QRIS: ${res.message}")
                else -> {}
            }
        }
    }

    fun loadTransactions(period: CashierTrxPeriod = CashierTrxPeriod.TODAY) {
        viewModelScope.launch {
            _trxListState.value = CashierTrxListState.Loading
            val startIso = buildStartIsoUtc(period)
            when (val res = repository.getTransactions(startIso)) {
                is Result.Success -> {
                    val paidTotal = res.data
                        .filter { it.status.equals("paid", true) }
                        .sumOf { it.grandTotal }
                    _trxListState.value = CashierTrxListState.Success(res.data, paidTotal)
                }

                is Result.Error -> {
                    _trxListState.value = CashierTrxListState.Error(res.message)
                    _toastMessage.emit("Error: ${res.message}")
                }

                else -> {}
            }
        }
    }

    private fun buildStartIsoUtc(period: CashierTrxPeriod): String? {
        if (period == CashierTrxPeriod.ALL) return null
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (period == CashierTrxPeriod.WEEK) add(Calendar.DAY_OF_YEAR, -6)
        }
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(cal.time)
    }
}