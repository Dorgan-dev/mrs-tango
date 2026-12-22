package com.example.mrs_tango.owner.cashier

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mrs_tango.core.data.model.UserProfileModel
import com.example.mrs_tango.core.data.repository.OwnerCashierRepository
import com.example.mrs_tango.core.utils.Result
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class OwnerCashierDataState {
    object Loading : OwnerCashierDataState()
    data class Success(val users: List<UserProfileModel>) : OwnerCashierDataState()
    data class Error(val message: String) : OwnerCashierDataState()
}

sealed class OwnerCashierActionState {
    object Idle : OwnerCashierActionState()
    data class Success(val message: String) : OwnerCashierActionState()
    data class Error(val message: String) : OwnerCashierActionState()
}

class OwnerCashierViewModel(
    private val repository: OwnerCashierRepository = OwnerCashierRepository()
) : ViewModel() {

    private val _dataState = MutableStateFlow<OwnerCashierDataState>(OwnerCashierDataState.Loading)
    val dataState: StateFlow<OwnerCashierDataState> = _dataState.asStateFlow()

    private val _actionState = MutableSharedFlow<OwnerCashierActionState>(extraBufferCapacity = 1)
    val actionState: SharedFlow<OwnerCashierActionState> = _actionState.asSharedFlow()

    // Memuat daftar kasir dari repository lalu memperbarui state data atau memancarkan pesan error.
    fun loadUsers() {
        viewModelScope.launch {
            _dataState.value = OwnerCashierDataState.Loading
            when (val res = repository.getCashiers()) {
                is Result.Success -> _dataState.value = OwnerCashierDataState.Success(res.data)
                is Result.Error -> {
                    _dataState.value = OwnerCashierDataState.Error(res.message)
                    _actionState.emit(OwnerCashierActionState.Error(res.message))
                }
                else -> Unit
            }
        }
    }

    // Memvalidasi input lalu menyimpan data kasir baru atau memperbarui kasir yang sudah ada.
    fun saveCashier(
        existingId: String?,
        name: String,
        email: String,
        phone: String?,
        password: String? = null,
        isActive: Boolean
    ) {
        if (name.isBlank() || (existingId == null && email.isBlank())) {
            _actionState.tryEmit(OwnerCashierActionState.Error("Nama dan email kasir wajib diisi"))
            return
        }

        viewModelScope.launch {
            val res = if (existingId == null) {
                repository.createCashier(name, email, phone, password, isActive)
            } else {
                repository.updateCashier(existingId, name, phone, password, isActive)
            }

            when (res) {
                is Result.Success -> {
                    _actionState.emit(
                        OwnerCashierActionState.Success(
                            if (existingId == null) "Kasir berhasil ditambahkan" else "Data kasir diperbarui"
                        )
                    )
                    loadUsers()
                }
                is Result.Error -> _actionState.emit(OwnerCashierActionState.Error(res.message))
                else -> Unit
            }
        }
    }

    // Mengubah status aktif kasir melalui repository lalu memuat ulang daftar pengguna.
    fun toggleUserActive(user: UserProfileModel, isActive: Boolean) {
        val uid = user.id ?: return
        viewModelScope.launch {
            when (val res = repository.toggleActive(uid, isActive)) {
                is Result.Success -> {
                    _actionState.emit(
                        OwnerCashierActionState.Success(
                            if (isActive) "Kasir diaktifkan" else "Kasir dinonaktifkan"
                        )
                    )
                }
                is Result.Error -> _actionState.emit(OwnerCashierActionState.Error(res.message))
                else -> Unit
            }
            loadUsers()
        }
    }

    fun deleteCashier(user: UserProfileModel) {
        val userId = user.id
        if (userId.isBlank()) {
            viewModelScope.launch {
                _actionState.emit(OwnerCashierActionState.Error("ID kasir tidak valid"))
            }
            return
        }
        viewModelScope.launch {
            when (val res = repository.softDeleteCashier(userId)) {
                is Result.Success -> {
                    _actionState.emit(
                        OwnerCashierActionState.Success("Akun kasir \"${user.name ?: user.email}\" berhasil dihapus")
                    )
                    loadUsers()
                }
                is Result.Error -> {
                    _actionState.emit(OwnerCashierActionState.Error(res.message))
                }

                else -> {}
            }
        }
    }
}