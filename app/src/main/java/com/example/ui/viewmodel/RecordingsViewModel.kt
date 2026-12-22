package com.example.ui.viewmodel

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.media.RecordingsRepository
import com.example.data.model.RecordingItem
import com.example.data.model.SortOrder
import com.example.data.preferences.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RecordingsUiState(
    val items: List<RecordingItem> = emptyList(),
    val isLoading: Boolean = false,
    val searchQuery: String = "",
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val isGridView: Boolean = true,
    val selectedIds: Set<Long> = emptySet(),
    val message: String? = null
) {
    val isMultiSelectActive: Boolean get() = selectedIds.isNotEmpty()
}

class RecordingsViewModel(
    private val recordingsRepository: RecordingsRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(RecordingsUiState())
    val uiState: StateFlow<RecordingsUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val folder = settingsRepository.getCurrent().saveFolderName
            val list = recordingsRepository.loadRecordings(
                folderName = folder,
                query = _uiState.value.searchQuery,
                sortOrder = _uiState.value.sortOrder
            )
            _uiState.update { it.copy(items = list, isLoading = false) }
        }
    }

    fun updateSearch(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        refresh()
    }

    fun updateSort(order: SortOrder) {
        _uiState.update { it.copy(sortOrder = order) }
        refresh()
    }

    fun toggleLayout() {
        _uiState.update { it.copy(isGridView = !it.isGridView) }
    }

    fun toggleSelection(id: Long) {
        _uiState.update { state ->
            val next = if (id in state.selectedIds) state.selectedIds - id else state.selectedIds + id
            state.copy(selectedIds = next)
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedIds = emptySet()) }
    }

    fun renameSelected(newName: String) {
        val selected = _uiState.value.selectedIds
        val item = _uiState.value.items.firstOrNull { it.id in selected } ?: return
        viewModelScope.launch {
            val ok = recordingsRepository.renameRecording(item.uri, newName)
            _uiState.update {
                it.copy(
                    selectedIds = emptySet(),
                    message = if (ok) "renamed" else "rename failed"
                )
            }
            refresh()
        }
    }

    fun deleteSelected() {
        val uris = _uiState.value.items.filter { it.id in _uiState.value.selectedIds }.map { it.uri }
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val removed = recordingsRepository.deleteRecordings(uris)
            _uiState.update {
                it.copy(
                    selectedIds = emptySet(),
                    message = "deleted $removed file${if (removed == 1) "" else "s"}"
                )
            }
            refresh()
        }
    }

    fun buildShareIntent(): Intent? {
        val uris = _uiState.value.items.filter { it.id in _uiState.value.selectedIds }.map { it.uri }
        return recordingsRepository.buildShareIntent(uris)
    }

    suspend fun loadThumbnail(uri: Uri): Bitmap? = recordingsRepository.loadThumbnail(uri)

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    class Factory(
        private val recordingsRepository: RecordingsRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            RecordingsViewModel(recordingsRepository, settingsRepository) as T
    }
}
