package com.example.mrs_tango.cashier.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mrs_tango.core.data.repository.CashierDashboardRepository
import com.example.mrs_tango.core.data.repository.CashierDashboardSummary
import com.example.mrs_tango.core.utils.Result
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class CashierDashboardState {
    object Loading : CashierDashboardState()
    data class Success(val summary: CashierDashboardSummary) : CashierDashboardState()
    data class Error(val message: String) : CashierDashboardState()
}

class CashierDashboardViewModel(
    private val repository: CashierDashboardRepository = CashierDashboardRepository()
) : ViewModel() {

    private val _state = MutableStateFlow<CashierDashboardState>(CashierDashboardState.Loading)
    val state: StateFlow<CashierDashboardState> = _state.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    fun loadSummary() {
        viewModelScope.launch {
            _state.value = CashierDashboardState.Loading
            when (val res = repository.getDashboardSummary()) {
                is Result.Success -> _state.value = CashierDashboardState.Success(res.data)
                is Result.Error -> {
                    _state.value = CashierDashboardState.Error(res.message)
                    _toastMessage.emit("Error: ${res.message}")
                }

                else -> {}
            }
        }
    }
}