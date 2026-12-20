package com.nongskuy.app.ui.screens.profile

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nongskuy.app.core.ApiResult
import com.nongskuy.app.core.AppContainer
import com.nongskuy.app.data.local.LocalFileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FilesUiState(
    val files: List<LocalFileRepository.LocalFileEntry> = emptyList(),
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val viewingEntry: LocalFileRepository.LocalFileEntry? = null,
    val viewingContent: String? = null,
    val entryToDelete: LocalFileRepository.LocalFileEntry? = null,
)

/**
 * ViewModel penyimpanan file lokal.
 *
 * Mendukung daftar file, membaca isi file, menghapus, dan menyalin ke
 * lokasi penyimpanan pilihan pengguna (Storage Access Framework).
 */
class FilesViewModel : ViewModel() {

    private val repository = AppContainer.localFileRepository

    private val _uiState = MutableStateFlow(FilesUiState())
    val uiState: StateFlow<FilesUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val files = repository.listFiles()
            _uiState.update { it.copy(isLoading = false, files = files) }
        }
    }

    fun openFile(entry: LocalFileRepository.LocalFileEntry) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            when (val result = repository.readText(entry)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isBusy = false, viewingEntry = entry, viewingContent = result.data)
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isBusy = false, errorMessage = result.message)
                }
            }
        }
    }

    fun closeFile() = _uiState.update { it.copy(viewingEntry = null, viewingContent = null) }

    fun requestDelete(entry: LocalFileRepository.LocalFileEntry) =
        _uiState.update { it.copy(entryToDelete = entry) }

    fun cancelDelete() = _uiState.update { it.copy(entryToDelete = null) }

    fun confirmDelete() {
        val entry = _uiState.value.entryToDelete ?: return
        _uiState.update { it.copy(entryToDelete = null) }
        viewModelScope.launch {
            when (val result = repository.delete(entry)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            files = it.files.filterNot { file -> file.path == entry.path },
                            infoMessage = "File ${entry.name} dihapus",
                        )
                    }
                }

                is ApiResult.Failure -> _uiState.update { it.copy(errorMessage = result.message) }
            }
        }
    }

    /** Menyalin file ke lokasi yang dipilih pengguna lewat dialog sistem. */
    fun copyTo(entry: LocalFileRepository.LocalFileEntry, destination: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            when (val result = repository.copyToUri(entry, destination)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isBusy = false, infoMessage = "File disalin ke lokasi pilihan Anda")
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isBusy = false, errorMessage = result.message)
                }
            }
        }
    }

    fun shareIntent(entry: LocalFileRepository.LocalFileEntry) = repository.shareIntent(entry)

    fun suggestedFileName(entry: LocalFileRepository.LocalFileEntry) = entry.name

    fun onMessageConsumed() =
        _uiState.update { it.copy(infoMessage = null, errorMessage = null) }
}
