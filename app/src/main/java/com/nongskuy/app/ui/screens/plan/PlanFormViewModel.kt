package com.nongskuy.app.ui.screens.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nongskuy.app.core.ApiResult
import com.nongskuy.app.core.AppContainer
import com.nongskuy.app.core.DateTimeUtils
import com.nongskuy.app.core.Validators
import com.nongskuy.app.data.model.Cafe
import com.nongskuy.app.data.model.CreatePlanRequest
import com.nongskuy.app.data.model.HangoutPlan
import com.nongskuy.app.data.model.UpdatePlanRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlanFormUiState(
    val planId: Long = 0,
    val isEditMode: Boolean = false,
    val title: String = "",
    val description: String = "",
    val cafeId: Long = 0,
    val cafeName: String = "",
    val dateInput: String = DateTimeUtils.todayInput(),
    val timeInput: String = DateTimeUtils.nowTimeInput(),
    val maxParticipants: String = "4",
    val genderPreference: String = HangoutPlan.GENDER_ANY,
    val cafes: List<Cafe> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingCafes: Boolean = false,
    val isSaving: Boolean = false,
    val showCafePicker: Boolean = false,
    val cafeSearch: String = "",
    val titleError: String? = null,
    val cafeError: String? = null,
    val dateError: String? = null,
    val participantsError: String? = null,
    val errorMessage: String? = null,
    val isSaved: Boolean = false,
)

/**
 * ViewModel form rencana nongkrong (tambah dan ubah).
 *
 * Selain validasi teks, form memvalidasi kombinasi tanggal + jam: jadwal
 * nongkrong tidak boleh berada di masa lalu.
 */
class PlanFormViewModel : ViewModel() {

    private val planRepository = AppContainer.planRepository
    private val cafeRepository = AppContainer.cafeRepository

    private val _uiState = MutableStateFlow(PlanFormUiState())
    val uiState: StateFlow<PlanFormUiState> = _uiState.asStateFlow()

    private var loadedPlanId: Long = 0

    /**
     * @param planId 0 berarti mode tambah
     * @param preselectedCafeId dipakai saat membuka form dari detail kafe
     */
    fun prepare(planId: Long, preselectedCafeId: Long? = null) {
        loadCafes()

        if (preselectedCafeId != null && preselectedCafeId > 0L && planId <= 0L) {
            _uiState.update { it.copy(cafeId = preselectedCafeId) }
        }

        if (planId <= 0L) {
            _uiState.update { it.copy(isEditMode = false, planId = 0) }
            return
        }
        if (loadedPlanId == planId) return
        loadedPlanId = planId

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, isEditMode = true, planId = planId) }
            when (val result = planRepository.getPlanDetail(planId)) {
                is ApiResult.Success -> {
                    val plan = result.data
                    val (date, time) = DateTimeUtils.splitForInput(plan.scheduledAt)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            title = plan.title,
                            description = plan.description.orEmpty(),
                            cafeId = plan.cafeId,
                            cafeName = plan.cafeName.orEmpty(),
                            dateInput = date,
                            timeInput = time,
                            maxParticipants = plan.maxParticipants.toString(),
                            genderPreference = plan.genderPreference,
                        )
                    }
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.message)
                }
            }
        }
    }

    private fun loadCafes() {
        if (_uiState.value.cafes.isNotEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCafes = true) }
            when (val result = cafeRepository.getCafes(sort = "name", limit = 100)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isLoadingCafes = false, cafes = result.data)
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isLoadingCafes = false, errorMessage = result.message)
                }
            }
        }
    }

    fun onTitleChange(value: String) =
        _uiState.update { it.copy(title = value, titleError = null, errorMessage = null) }

    fun onDescriptionChange(value: String) = _uiState.update { it.copy(description = value) }

    fun onDateChange(value: String) =
        _uiState.update { it.copy(dateInput = value, dateError = null) }

    fun onTimeChange(value: String) =
        _uiState.update { it.copy(timeInput = value, dateError = null) }

    fun onMaxParticipantsChange(value: String) =
        _uiState.update {
            it.copy(maxParticipants = value.filter { char -> char.isDigit() }, participantsError = null)
        }

    fun onGenderPreferenceChange(value: String) =
        _uiState.update { it.copy(genderPreference = value) }

    fun openCafePicker() = _uiState.update { it.copy(showCafePicker = true, cafeSearch = "") }

    fun dismissCafePicker() = _uiState.update { it.copy(showCafePicker = false) }

    fun onCafeSearchChange(value: String) = _uiState.update { it.copy(cafeSearch = value) }

    fun selectCafe(cafe: Cafe) = _uiState.update {
        it.copy(cafeId = cafe.id, cafeName = cafe.name, cafeError = null, showCafePicker = false)
    }

    /** Kafe yang lolos filter pencarian pada dialog pemilihan. */
    fun filteredCafes(): List<Cafe> {
        val keyword = Validators.normalizeForSearch(_uiState.value.cafeSearch)
        if (keyword.isBlank()) return _uiState.value.cafes
        return _uiState.value.cafes.filter { cafe ->
            Validators.normalizeForSearch(cafe.name).contains(keyword) ||
                Validators.normalizeForSearch(cafe.address).contains(keyword)
        }
    }

    /** Mengisi tanggal dengan cepat: hari ini, besok, atau lusa. */
    fun setQuickDate(offsetDays: Long) {
        val date = java.time.LocalDate.now().plusDays(offsetDays).toString()
        _uiState.update { it.copy(dateInput = date, dateError = null) }
    }

    fun save() {
        val current = _uiState.value
        val titleError = Validators.validatePlanTitle(current.title)
        val cafeError = if (current.cafeId <= 0L) "Pilih kafe untuk rencana ini" else null
        val participantsError = Validators.validateMaxParticipants(current.maxParticipants)

        val isoDateTime = DateTimeUtils.toIsoFromInput(current.dateInput, current.timeInput)
        val dateError = when {
            isoDateTime == null -> "Format tanggal harus yyyy-MM-dd dan jam HH:mm"
            DateTimeUtils.isInThePast(isoDateTime) -> "Jadwal tidak boleh di masa lalu"
            else -> null
        }

        if (titleError != null || cafeError != null || participantsError != null || dateError != null) {
            _uiState.update {
                it.copy(
                    titleError = titleError,
                    cafeError = cafeError,
                    participantsError = participantsError,
                    dateError = dateError,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }

            val result = if (current.isEditMode) {
                planRepository.updatePlan(
                    current.planId,
                    UpdatePlanRequest(
                        title = current.title.trim(),
                        cafeId = current.cafeId,
                        scheduledAt = isoDateTime,
                        maxParticipants = current.maxParticipants.toInt(),
                        description = current.description.trim(),
                        genderPreference = current.genderPreference,
                    ),
                )
            } else {
                planRepository.createPlan(
                    CreatePlanRequest(
                        title = current.title.trim(),
                        cafeId = current.cafeId,
                        scheduledAt = isoDateTime.orEmpty(),
                        maxParticipants = current.maxParticipants.toInt(),
                        description = current.description.trim(),
                        genderPreference = current.genderPreference,
                    ),
                )
            }

            when (result) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isSaving = false, isSaved = true)
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.message)
                }
            }
        }
    }

    fun onMessageConsumed() = _uiState.update { it.copy(errorMessage = null) }
}
