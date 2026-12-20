package com.nongskuy.app.ui.screens.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nongskuy.app.core.ApiResult
import com.nongskuy.app.core.AppContainer
import com.nongskuy.app.data.model.HangoutPlan
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Cakupan data yang ditampilkan pada daftar rencana. */
enum class PlanScope(val label: String) {
    ALL("Semua"),
    MINE("Rencana Saya"),
    JOINED("Saya Ikuti"),
}

data class PlanListUiState(
    val query: String = "",
    val scope: PlanScope = PlanScope.ALL,
    val statusFilter: String? = null,
    val plans: List<HangoutPlan> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
)

/**
 * ViewModel daftar rencana nongkrong.
 * Mendukung pencarian (debounce), filter status, dan pemilihan cakupan data.
 */
class PlanListViewModel : ViewModel() {

    private val repository = AppContainer.planRepository

    private val _uiState = MutableStateFlow(PlanListUiState())
    val uiState: StateFlow<PlanListUiState> = _uiState.asStateFlow()

    private val _planToDelete = MutableStateFlow<HangoutPlan?>(null)
    val planToDelete: StateFlow<HangoutPlan?> = _planToDelete.asStateFlow()

    private var searchJob: Job? = null

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val current = _uiState.value
            val result = repository.getPlans(
                query = current.query,
                status = current.statusFilter,
                mine = current.scope == PlanScope.MINE,
                joined = current.scope == PlanScope.JOINED,
                upcoming = current.scope == PlanScope.ALL,
                sort = "soonest",
                origin = AppContainer.lastKnownLocation(),
            )
            when (result) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isLoading = false, plans = result.data)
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
            delay(400)
            load()
        }
    }

    fun onScopeChange(scope: PlanScope) {
        _uiState.update { it.copy(scope = scope) }
        load()
    }

    fun onStatusChange(status: String?) {
        _uiState.update { it.copy(statusFilter = status) }
        load()
    }

    fun requestDelete(plan: HangoutPlan) {
        _planToDelete.value = plan
    }

    fun cancelDelete() {
        _planToDelete.value = null
    }

    fun confirmDelete() {
        val plan = _planToDelete.value ?: return
        _planToDelete.value = null
        viewModelScope.launch {
            when (val result = repository.deletePlan(plan.id)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        plans = it.plans.filterNot { item -> item.id == plan.id },
                        infoMessage = "Rencana berhasil dihapus",
                    )
                }

                is ApiResult.Failure -> _uiState.update { it.copy(errorMessage = result.message) }
            }
        }
    }

    fun onMessageConsumed() = _uiState.update { it.copy(infoMessage = null, errorMessage = null) }
}
