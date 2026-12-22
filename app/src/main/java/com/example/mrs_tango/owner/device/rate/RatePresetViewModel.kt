package com.example.mrs_tango.owner.device.rate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mrs_tango.core.data.model.RatePresetItem
import com.example.mrs_tango.core.data.repository.DeviceRatePresetRepository
import com.example.mrs_tango.core.utils.Result
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class RatePresetRow(
    val preset: RatePresetItem,
    val isSelected: Boolean
)

class RatePresetViewModel(
    private val repository: DeviceRatePresetRepository = DeviceRatePresetRepository()
) : ViewModel() {

    private var allPresets: List<RatePresetItem> = emptyList()
    private val selectedKeys = mutableSetOf<String>()
    private var searchQuery: String = ""

    private val _rows = MutableStateFlow<List<RatePresetRow>>(emptyList())
    val rows: StateFlow<List<RatePresetRow>> = _rows.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val _appliedEvent = MutableSharedFlow<List<RatePresetItem>>(extraBufferCapacity = 1)
    val appliedEvent: SharedFlow<List<RatePresetItem>> = _appliedEvent.asSharedFlow()

    fun loadPresets(targetDeviceId: String?) {
        viewModelScope.launch {
            _isLoading.value = true
            when (val res = repository.getUniqueRatePresets(targetDeviceId)) {
                is Result.Success -> {
                    allPresets = res.data
                    selectedKeys.clear()
                    emitFilteredRows()
                }
                is Result.Error -> _toastMessage.emit("Error: ${res.message}")
                else -> {}
            }
            _isLoading.value = false
        }
    }

    fun setSearchQuery(query: String) {
        searchQuery = query.trim()
        emitFilteredRows()
    }

    fun toggleSelection(key: String, checked: Boolean) {
        val target = allPresets.firstOrNull { it.key == key } ?: return
        if (target.alreadyExistsOnDevice) return

        if (checked) selectedKeys.add(key) else selectedKeys.remove(key)
        emitFilteredRows()
    }

    fun getSelectedCount(): Int = selectedKeys.size

    fun applySelected(targetDeviceId: String?) {
        val chosen = allPresets.filter { selectedKeys.contains(it.key) }
        if (chosen.isEmpty()) {
            viewModelScope.launch {
                _toastMessage.emit("Pilih minimal 1 tarif terlebih dahulu")
            }
            return
        }

        // Mode tambah perangkat baru (belum punya deviceId di DB) -> kembalikan ke pemanggil
        if (targetDeviceId.isNullOrBlank()) {
            viewModelScope.launch {
                _appliedEvent.emit(chosen)
            }
            return
        }

        // Mode perangkat sudah ada -> langsung simpan ke mobile.device_rates
        viewModelScope.launch {
            _isLoading.value = true
            when (val res = repository.applyPresetsToDevice(targetDeviceId, chosen)) {
                is Result.Success -> {
                    val addedCount = res.data
                    val msg = if (addedCount > 0) {
                        "$addedCount tarif berhasil diterapkan ke perangkat"
                    } else {
                        "Semua tarif terpilih sudah terpasang di perangkat ini"
                    }
                    _toastMessage.emit(msg)
                    _appliedEvent.emit(chosen)
                }
                is Result.Error -> _toastMessage.emit("Gagal menerapkan tarif: ${res.message}")
                else -> {}
            }
            _isLoading.value = false
        }
    }

    private fun emitFilteredRows() {
        val filtered = if (searchQuery.isBlank()) {
            allPresets
        } else {
            allPresets.filter {
                it.rateName.contains(searchQuery, ignoreCase = true) ||
                        it.pricePerHour.toString().contains(searchQuery)
            }
        }
        _rows.value = filtered.map { preset ->
            RatePresetRow(
                preset = preset,
                isSelected = selectedKeys.contains(preset.key)
            )
        }
    }
}