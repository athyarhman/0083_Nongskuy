package com.nongskuy.app.ui.screens.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nongskuy.app.core.ApiResult
import com.nongskuy.app.core.AppContainer
import com.nongskuy.app.data.local.LocalFileRepository
import com.nongskuy.app.data.model.HangoutPlan
import com.nongskuy.app.data.model.PlanParticipant
import com.nongskuy.app.data.model.User
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlanDetailUiState(
    val plan: HangoutPlan? = null,
    val participants: List<PlanParticipant> = emptyList(),
    val participantQuery: String = "",
    val filteredParticipants: List<PlanParticipant> = emptyList(),
    val canManage: Boolean = false,
    val isLoading: Boolean = true,
    val isActing: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val isAdmin: Boolean = false,
    val currentUserId: Long = 0,
    val currentUserName: String = "",
    val isDeleted: Boolean = false,
    val showJoinDialog: Boolean = false,
    val joinNote: String = "",
    val exportedEntry: LocalFileRepository.LocalFileEntry? = null,
    val exportMessage: String? = null,
) {
    val isHost: Boolean get() = plan?.isHost == true
    val canEdit: Boolean get() = isHost || isAdmin
    val myParticipant: PlanParticipant?
        get() = participants.firstOrNull { it.userId == currentUserId }

    /** Peserta yang ditampilkan: hasil pencarian bila kata kunci diisi. */
    val displayedParticipants: List<PlanParticipant>
        get() = if (participantQuery.isBlank()) participants else filteredParticipants
}

/**
 * ViewModel detail rencana nongkrong.
 *
 * Bertanggung jawab atas:
 *  - memuat detail rencana + peserta
 *  - pengajuan bergabung
 *  - persetujuan / penolakan / pengeluaran peserta (host & admin)
 *  - perubahan status rencana
 *  - ekspor detail rencana ke file lokal
 */
class PlanDetailViewModel : ViewModel() {

    private val planRepository = AppContainer.planRepository
    private val fileRepository = AppContainer.localFileRepository
    private val sessionManager = AppContainer.sessionManager

    private val _uiState = MutableStateFlow(PlanDetailUiState())
    val uiState: StateFlow<PlanDetailUiState> = _uiState.asStateFlow()

    private var loadedPlanId: Long = 0
    private var participantSearchJob: Job? = null

    init {
        viewModelScope.launch {
            sessionManager.currentUser.collect { user ->
                _uiState.update {
                    it.copy(
                        isAdmin = user?.isAdmin == true,
                        currentUserId = user?.id ?: 0L,
                        currentUserName = user?.name.orEmpty(),
                    )
                }
            }
        }
    }

    fun load(planId: Long) {
        loadedPlanId = planId
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val location = AppContainer.lastKnownLocation()
            val planDeferred = async { planRepository.getPlanDetail(planId, location) }
            val participantsDeferred = async { planRepository.getParticipants(planId) }

            val planResult = planDeferred.await()
            val participantsResult = participantsDeferred.await()

            if (planResult is ApiResult.Failure) {
                _uiState.update { it.copy(isLoading = false, errorMessage = planResult.message) }
                return@launch
            }

            _uiState.update {
                val fullParticipants = participantsResult.getOrNull() ?: it.participants
                it.copy(
                    isLoading = false,
                    plan = planResult.getOrNull() ?: it.plan,
                    participants = fullParticipants,
                    filteredParticipants = if (it.participantQuery.isBlank()) {
                        fullParticipants
                    } else {
                        it.filteredParticipants
                    },
                    canManage = (participantsResult.getOrNull() != null) &&
                        (planResult.getOrNull()?.isHost == true || it.isAdmin),
                )
            }

            // Bila pencarian sedang aktif, segarkan hasilnya setelah data peserta dimuat ulang.
            if (_uiState.value.participantQuery.isNotBlank()) {
                searchParticipantsNow()
            }
        }
    }

    /** Mengubah kata kunci pencarian peserta (dijeda 400 ms agar tidak membanjiri server). */
    fun onParticipantQueryChange(value: String) {
        _uiState.update { it.copy(participantQuery = value) }
        participantSearchJob?.cancel()
        if (value.isBlank()) {
            _uiState.update { it.copy(filteredParticipants = it.participants) }
            return
        }
        participantSearchJob = viewModelScope.launch {
            delay(400)
            searchParticipantsNow()
        }
    }

    private suspend fun searchParticipantsNow() {
        val planId = loadedPlanId
        val query = _uiState.value.participantQuery.trim()
        if (planId == 0L || query.isBlank()) {
            _uiState.update { it.copy(filteredParticipants = it.participants) }
            return
        }
        when (val result = planRepository.getParticipants(planId, query)) {
            is ApiResult.Success -> _uiState.update {
                if (it.participantQuery.trim() == query) {
                    it.copy(filteredParticipants = result.data)
                } else {
                    it
                }
            }

            is ApiResult.Failure -> _uiState.update {
                if (it.participantQuery.trim() == query) {
                    it.copy(errorMessage = result.message, filteredParticipants = emptyList())
                } else {
                    it
                }
            }
        }
    }

    fun openJoinDialog() {
        if (_uiState.value.isHost) {
            _uiState.update { it.copy(infoMessage = "Anda adalah pembuat rencana ini") }
            return
        }
        _uiState.update { it.copy(showJoinDialog = true, joinNote = "") }
    }

    fun dismissJoinDialog() = _uiState.update { it.copy(showJoinDialog = false) }

    fun onJoinNoteChange(value: String) = _uiState.update { it.copy(joinNote = value) }

    /** Mengajukan diri bergabung ke rencana. */
    fun joinPlan() {
        val plan = _uiState.value.plan ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isActing = true, showJoinDialog = false) }
            when (val result = planRepository.joinPlan(plan.id, _uiState.value.joinNote)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isActing = false,
                            infoMessage = "Permintaan bergabung terkirim. Tunggu persetujuan pembuat rencana.",
                        )
                    }
                    load(plan.id)
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isActing = false, errorMessage = result.message)
                }
            }
        }
    }

    fun approveParticipant(participant: PlanParticipant) {
        val planId = _uiState.value.plan?.id ?: return
        runParticipantAction(
            call = { planRepository.approveParticipant(planId, participant.id) },
            successMessage = "${participant.userName ?: "Peserta"} disetujui",
        )
    }

    fun rejectParticipant(participant: PlanParticipant) {
        val planId = _uiState.value.plan?.id ?: return
        runParticipantAction(
            call = { planRepository.rejectParticipant(planId, participant.id) },
            successMessage = "Permintaan ${participant.userName ?: "peserta"} ditolak",
        )
    }

    fun removeParticipant(participant: PlanParticipant) {
        val planId = _uiState.value.plan?.id ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isActing = true) }
            when (val result = planRepository.removeParticipant(planId, participant.id)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(isActing = false, infoMessage = "Peserta dikeluarkan dari rencana")
                    }
                    load(planId)
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isActing = false, errorMessage = result.message)
                }
            }
        }
    }

    fun changeStatus(status: String) {
        val planId = _uiState.value.plan?.id ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isActing = true) }
            when (val result = planRepository.updateStatus(planId, status)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(isActing = false, infoMessage = "Status rencana diubah menjadi $status")
                    }
                    load(planId)
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isActing = false, errorMessage = result.message)
                }
            }
        }
    }

    fun deletePlan() {
        val planId = _uiState.value.plan?.id ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isActing = true) }
            when (val result = planRepository.deletePlan(planId)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isActing = false, isDeleted = true)
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isActing = false, errorMessage = result.message)
                }
            }
        }
    }

    /**
     * Menyimpan detail rencana ke file teks di penyimpanan lokal perangkat.
     */
    fun exportToLocalFile() {
        val state = _uiState.value
        val plan = state.plan ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isActing = true, exportMessage = null) }
            val currentUser = state.currentUserId.takeIf { it != 0L }?.let { id ->
                User(id = id, name = state.currentUserName, email = "")
            }
            when (val result = fileRepository.exportPlanDetail(plan, state.participants, currentUser)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        isActing = false,
                        exportedEntry = result.data,
                        exportMessage = "Detail rencana disimpan sebagai ${result.data.name}",
                    )
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isActing = false, exportMessage = result.message)
                }
            }
        }
    }

    fun dismissExportMessage() = _uiState.update { it.copy(exportMessage = null) }

    fun onMessageConsumed() =
        _uiState.update { it.copy(infoMessage = null, errorMessage = null) }

    private fun runParticipantAction(
        call: suspend () -> ApiResult<PlanParticipant>,
        successMessage: String,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActing = true) }
            when (val result = call()) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isActing = false, infoMessage = successMessage) }
                    load(loadedPlanId)
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isActing = false, errorMessage = result.message)
                }
            }
        }
    }
}
