package com.example.mrs_tango.core.ui.device

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mrs_tango.core.data.model.DeviceFullDetail
import com.example.mrs_tango.core.data.repository.DeviceDetailsRepository
import com.example.mrs_tango.core.utils.Result
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class DeviceDetailState {
    object Loading : DeviceDetailState()
    data class Success(val detail: DeviceFullDetail) : DeviceDetailState()
    data class Error(val message: String) : DeviceDetailState()
}

class DeviceDetailViewModel(
    private val repository: DeviceDetailsRepository = DeviceDetailsRepository()
) : ViewModel() {

    private val _state = MutableStateFlow<DeviceDetailState>(DeviceDetailState.Loading)
    val state: StateFlow<DeviceDetailState> = _state.asStateFlow()

    fun loadDetail(deviceId: String) {
        viewModelScope.launch {
            _state.value = DeviceDetailState.Loading
            when (val res = repository.getDeviceFullDetail(deviceId)) {
                is Result.Success -> _state.value = DeviceDetailState.Success(res.data)
                is Result.Error -> _state.value = DeviceDetailState.Error(res.message)
                else -> {}
            }
        }
    }
}