package com.example.mrs_tango.owner.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mrs_tango.core.data.model.StoreSettingsForm
import com.example.mrs_tango.core.data.repository.OwnerSettingsRepository
import com.example.mrs_tango.core.utils.Result
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class OwnerSettingsState {
    object Loading : OwnerSettingsState()
    data class Loaded(val form: StoreSettingsForm) : OwnerSettingsState()
    data class Saved(val message: String) : OwnerSettingsState()
    data class Error(val message: String) : OwnerSettingsState()
}

class OwnerSettingsViewModel(
    private val repository: OwnerSettingsRepository = OwnerSettingsRepository()
) : ViewModel() {

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val _state = MutableStateFlow<OwnerSettingsState>(OwnerSettingsState.Loading)
    val state: StateFlow<OwnerSettingsState> = _state.asStateFlow()

    // Memuat data pengaturan toko dari repository dan memperbarui state UI sesuai hasilnya.
    fun loadSettings() {
        viewModelScope.launch {
            _state.value = OwnerSettingsState.Loading
            when (val res = repository.getSettings()) {
                is Result.Success -> _state.value = OwnerSettingsState.Loaded(res.data)
                is Result.Error -> _state.value = OwnerSettingsState.Error(res.message)
                else -> Unit
            }
        }
    }

    // Menyimpan perubahan pengaturan toko ke repository lalu memperbarui state menjadi Saved dan Loaded jika berhasil.
    fun saveSettings(form: StoreSettingsForm) {
        viewModelScope.launch {
            _state.value = OwnerSettingsState.Loading
            when (val res = repository.saveSettings(form)) {
                is Result.Success -> {
                    _state.value = OwnerSettingsState.Loaded(form)
                    _toastMessage.emit("Pengaturan toko, jam operasional & QRIS disimpan")
                }
                is Result.Error -> _state.value = OwnerSettingsState.Error(res.message)
                else -> Unit
            }
        }
    }
}