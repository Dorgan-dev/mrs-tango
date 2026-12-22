package com.example.mrs_tango.core.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mrs_tango.core.data.model.GameModel
import com.example.mrs_tango.core.data.repository.GameRepository
import com.example.mrs_tango.core.utils.Result
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class GamePickerRow(
    val game: GameModel,
    val isSelected: Boolean
)

class GameManagementViewModel(
    private val repository: GameRepository = GameRepository()
) : ViewModel() {

    private var allGames: List<GameModel> = emptyList()
    private val selectedIds = mutableSetOf<String>()
    private var searchQuery: String = ""

    private val _rows = MutableStateFlow<List<GamePickerRow>>(emptyList())
    val rows: StateFlow<List<GamePickerRow>> = _rows.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isFormSubmitting = MutableStateFlow(false)
    val isFormSubmitting: StateFlow<Boolean> = _isFormSubmitting.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val _formSavedEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val formSavedEvent: SharedFlow<Unit> = _formSavedEvent.asSharedFlow()

    private val _deviceGamesSavedEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val deviceGamesSavedEvent: SharedFlow<Unit> = _deviceGamesSavedEvent.asSharedFlow()

    fun loadForDevice(deviceId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            val gamesRes = repository.getAllGames()
            val installedRes = repository.getInstalledGameIds(deviceId)

            if (gamesRes is Result.Success) {
                allGames = gamesRes.data
            } else if (gamesRes is Result.Error) {
                _toastMessage.emit("Error: ${gamesRes.message}")
            }

            if (installedRes is Result.Success) {
                selectedIds.clear()
                selectedIds.addAll(installedRes.data)
            } else if (installedRes is Result.Error) {
                _toastMessage.emit("Error: ${installedRes.message}")
            }

            emitFilteredRows()
            _isLoading.value = false
        }
    }

    fun setSearchQuery(query: String) {
        searchQuery = query.trim()
        emitFilteredRows()
    }

    fun toggleSelection(gameId: String, checked: Boolean) {
        if (checked) selectedIds.add(gameId) else selectedIds.remove(gameId)
        emitFilteredRows()
    }

    fun getSelectedCount(): Int = selectedIds.size

    fun saveGame(
        existingGame: GameModel?,
        name: String,
        genre: String,
        description: String?,
        coverBytes: ByteArray?,
        autoSelectNewGame: Boolean = true
    ) {
        viewModelScope.launch {
            _isFormSubmitting.value = true
            val res = if (existingGame == null) {
                repository.createGame(name, genre, description, coverBytes)
            } else {
                repository.updateGame(
                    gameId = existingGame.id,
                    name = name,
                    genre = genre,
                    description = description,
                    newCoverBytes = coverBytes,
                    oldCoverUrl = existingGame.coverUrl,
                    oldStoragePath = existingGame.storagePath
                )
            }

            when (res) {
                is Result.Success -> {
                    val savedGame = res.data
                    allGames = if (existingGame == null) {
                        if (autoSelectNewGame) selectedIds.add(savedGame.id)
                        (allGames + savedGame).sortedBy { it.name.lowercase() }
                    } else {
                        allGames.map { if (it.id == savedGame.id) savedGame else it }
                            .sortedBy { it.name.lowercase() }
                    }
                    emitFilteredRows()
                    _toastMessage.emit(
                        if (existingGame == null) "Game ditambahkan ke daftar master"
                        else "Data game diperbarui"
                    )
                    _formSavedEvent.emit(Unit)
                }
                is Result.Error -> _toastMessage.emit("Gagal menyimpan game: ${res.message}")
                else -> {}
            }
            _isFormSubmitting.value = false
        }
    }

    fun deleteGame(game: GameModel) {
        viewModelScope.launch {
            _isLoading.value = true
            when (val res = repository.deleteGame(game.id, game.storagePath)) {
                is Result.Success -> {
                    allGames = allGames.filterNot { it.id == game.id }
                    selectedIds.remove(game.id)
                    emitFilteredRows()
                    _toastMessage.emit("Game \"${game.name}\" dihapus")
                }
                is Result.Error -> _toastMessage.emit("Gagal menghapus game: ${res.message}")
                else -> {}
            }
            _isLoading.value = false
        }
    }

    fun saveDeviceGames(deviceId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            // Pastikan hanya ID yang masih ada di master list yang disimpan
            val validIds = allGames.map { it.id }.toSet()
            val cleanSelection = selectedIds.intersect(validIds)

            when (val res = repository.syncDeviceGames(deviceId, cleanSelection)) {
                is Result.Success -> {
                    _toastMessage.emit("Daftar game perangkat berhasil disimpan")
                    _deviceGamesSavedEvent.emit(Unit)
                }
                is Result.Error -> _toastMessage.emit("Gagal menyimpan: ${res.message}")
                else -> {}
            }
            _isLoading.value = false
        }
    }

    private fun emitFilteredRows() {
        val filtered = if (searchQuery.isBlank()) {
            allGames
        } else {
            allGames.filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                        it.genre.contains(searchQuery, ignoreCase = true)
            }
        }
        _rows.value = filtered.map { game ->
            GamePickerRow(game = game, isSelected = selectedIds.contains(game.id))
        }
    }
}