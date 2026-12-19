package com.nongskuy.app.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nongskuy.app.core.ApiResult
import com.nongskuy.app.core.AppContainer
import com.nongskuy.app.core.Coordinates
import com.nongskuy.app.data.model.Cafe
import com.nongskuy.app.data.model.HangoutPlan
import com.nongskuy.app.data.model.User
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * State halaman beranda.
 */
data class HomeUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val nearbyCafes: List<Cafe> = emptyList(),
    val upcomingPlans: List<HangoutPlan> = emptyList(),
    val location: Coordinates? = null,
    val locationMessage: String? = null,
    val errorMessage: String? = null,
    val currentUser: User? = null,
)

/**
 * ViewModel beranda.
 *
 * Memuat dua sumber data secara paralel:
 * 1. Kafe terdekat (Location Based Service) berdasarkan posisi perangkat.
 * 2. Rencana nongkrong mendatang yang masih terbuka.
 */
class HomeViewModel : ViewModel() {

    private val cafeRepository = AppContainer.cafeRepository
    private val planRepository = AppContainer.planRepository
    private val sessionManager = AppContainer.sessionManager

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sessionManager.currentUser.collect { user ->
                _uiState.update { it.copy(currentUser = user) }
            }
        }
        load()
    }

    /** Memuat ulang seluruh data beranda. */
    fun load(isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && it.nearbyCafes.isEmpty(),
                    isRefreshing = isRefresh,
                    errorMessage = null,
                )
            }

            val location = resolveLocation(forceRefresh = isRefresh)

            // Kedua permintaan dijalankan bersamaan agar beranda cepat tampil.
            val cafesDeferred = async {
                if (location != null) {
                    cafeRepository.getNearbyCafes(location, radiusKm = 30.0, limit = 6)
                } else {
                    cafeRepository.getCafes(sort = "rating", limit = 6)
                }
            }
            val plansDeferred = async {
                planRepository.getPlans(upcoming = true, status = "OPEN", sort = "soonest", limit = 6)
            }

            val cafesResult = cafesDeferred.await()
            val plansResult = plansDeferred.await()

            val error = when {
                cafesResult is ApiResult.Failure && plansResult is ApiResult.Failure ->
                    cafesResult.message

                else -> null
            }

            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    isRefreshing = false,
                    nearbyCafes = cafesResult.getOrNull() ?: state.nearbyCafes,
                    upcomingPlans = plansResult.getOrNull() ?: state.upcomingPlans,
                    location = location,
                    locationMessage = if (location == null) {
                        "Izin lokasi belum aktif. Aktifkan agar kafe terdekat bisa diurutkan dari posisi Anda."
                    } else {
                        null
                    },
                    errorMessage = error,
                )
            }
        }
    }

    /** Dipanggil setelah pengguna memberi izin lokasi. */
    fun onLocationPermissionGranted() {
        load()
    }

    private suspend fun resolveLocation(forceRefresh: Boolean = false): Coordinates? =
        AppContainer.currentLocation(forceRefresh) ?: AppContainer.lastKnownLocation()

    fun onErrorConsumed() = _uiState.update { it.copy(errorMessage = null) }
}
