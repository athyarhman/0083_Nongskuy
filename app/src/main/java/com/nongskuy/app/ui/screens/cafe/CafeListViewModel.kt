package com.nongskuy.app.ui.screens.cafe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nongskuy.app.core.ApiResult
import com.nongskuy.app.core.AppContainer
import com.nongskuy.app.core.Coordinates
import com.nongskuy.app.data.model.Cafe
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Pilihan pengurutan daftar kafe. */
enum class CafeSort(val apiValue: String, val label: String) {
    NEAREST("distance", "Terdekat"),
    RATING("rating", "Rating"),
    NAME("name", "Nama"),
}

data class CafeListUiState(
    val query: String = "",
    val priceFilter: String? = null,
    val sort: CafeSort = CafeSort.NEAREST,
    val cafes: List<Cafe> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val isAdmin: Boolean = false,
    val location: Coordinates? = null,
)

/**
 * ViewModel daftar kafe.
 *
 * Menangani pencarian (dengan jeda 400 ms agar tidak membanjiri server),
 * filter rentang harga, pengurutan, dan penghapusan data oleh admin.
 */
class CafeListViewModel : ViewModel() {

    private val repository = AppContainer.cafeRepository
    private val sessionManager = AppContainer.sessionManager

    private val _uiState = MutableStateFlow(CafeListUiState())
    val uiState: StateFlow<CafeListUiState> = _uiState.asStateFlow()

    /** Kafe yang sedang menunggu konfirmasi hapus. */
    private val _cafeToDelete = MutableStateFlow<Cafe?>(null)
    val cafeToDelete: StateFlow<Cafe?> = _cafeToDelete.asStateFlow()

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            sessionManager.currentUser.collect { user ->
                _uiState.update { it.copy(isAdmin = user?.isAdmin == true) }
            }
        }
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val location = AppContainer.lastKnownLocation()
            val current = _uiState.value
            val result = repository.getCafes(
                query = current.query,
                priceRange = current.priceFilter,
                sort = current.sort.apiValue,
                origin = location,
            )
            when (result) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isLoading = false, cafes = result.data, location = location)
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.message)
                }
            }
        }
    }

    fun onQueryChange(value: String) {
        _uiState.update { it.copy(query = value) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(400) // debounce pencarian
            load()
        }
    }

    fun onPriceFilterChange(value: String?) {
        _uiState.update { it.copy(priceFilter = value) }
        load()
    }

    fun onSortChange(value: CafeSort) {
        _uiState.update { it.copy(sort = value) }
        load()
    }

    fun requestDelete(cafe: Cafe) {
        _cafeToDelete.value = cafe
    }

    fun cancelDelete() {
        _cafeToDelete.value = null
    }

    fun confirmDelete() {
        val cafe = _cafeToDelete.value ?: return
        _cafeToDelete.value = null
        viewModelScope.launch {
            when (val result = repository.deleteCafe(cafe.id)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            cafes = it.cafes.filterNot { item -> item.id == cafe.id },
                            infoMessage = "Kafe \"${cafe.name}\" berhasil dihapus",
                        )
                    }
                }

                is ApiResult.Failure -> _uiState.update { it.copy(errorMessage = result.message) }
            }
        }
    }

    fun onMessageConsumed() = _uiState.update { it.copy(infoMessage = null, errorMessage = null) }
}
