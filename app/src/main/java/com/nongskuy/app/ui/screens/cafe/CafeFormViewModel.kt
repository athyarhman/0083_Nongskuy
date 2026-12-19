package com.nongskuy.app.ui.screens.cafe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nongskuy.app.core.ApiResult
import com.nongskuy.app.core.AppContainer
import com.nongskuy.app.core.Validators
import com.nongskuy.app.data.model.Cafe
import com.nongskuy.app.data.model.CreateCafeRequest
import com.nongskuy.app.data.model.UpdateCafeRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * State form kafe (tambah dan ubah memakai form yang sama).
 */
data class CafeFormUiState(
    val cafeId: Long = 0,
    val name: String = "",
    val address: String = "",
    val district: String = "",
    val latitude: String = "",
    val longitude: String = "",
    val priceRange: String = Cafe.PRICE_MURAH,
    val openTime: String = "08:00",
    val closeTime: String = "22:00",
    val facilities: String = "WiFi, Parkir",
    val description: String = "",
    val photoUrl: String = "",
    val nameError: String? = null,
    val addressError: String? = null,
    val latitudeError: String? = null,
    val longitudeError: String? = null,
    val openTimeError: String? = null,
    val closeTimeError: String? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val isSaved: Boolean = false,
    val isEditMode: Boolean = false,
)

/**
 * ViewModel form kafe khusus admin.
 *
 * Menyediakan tombol "Gunakan lokasi saya" agar admin dapat mengisi
 * koordinat kafe langsung dari GPS perangkat (memanfaatkan LocationProvider).
 */
class CafeFormViewModel : ViewModel() {

    private val repository = AppContainer.cafeRepository

    private val _uiState = MutableStateFlow(CafeFormUiState())
    val uiState: StateFlow<CafeFormUiState> = _uiState.asStateFlow()

    /** Memuat data kafe bila berada pada mode ubah. */
    fun load(cafeId: Long) {
        if (cafeId <= 0L) {
            _uiState.update { it.copy(isEditMode = false, cafeId = 0) }
            return
        }
        if (_uiState.value.cafeId == cafeId && _uiState.value.isEditMode) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, cafeId = cafeId, isEditMode = true) }
            when (val result = repository.getCafeDetail(cafeId)) {
                is ApiResult.Success -> {
                    val cafe = result.data
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            name = cafe.name,
                            address = cafe.address,
                            district = cafe.district.orEmpty(),
                            latitude = cafe.latitude.toString(),
                            longitude = cafe.longitude.toString(),
                            priceRange = cafe.priceRange,
                            openTime = cafe.openTime.orEmpty(),
                            closeTime = cafe.closeTime.orEmpty(),
                            facilities = cafe.facilities.joinToString(", "),
                            description = cafe.description.orEmpty(),
                            photoUrl = cafe.photoUrl.orEmpty(),
                        )
                    }
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.message)
                }
            }
        }
    }

    fun onNameChange(value: String) =
        _uiState.update { it.copy(name = value, nameError = null, errorMessage = null) }

    fun onAddressChange(value: String) =
        _uiState.update { it.copy(address = value, addressError = null, errorMessage = null) }

    fun onDistrictChange(value: String) = _uiState.update { it.copy(district = value) }

    fun onLatitudeChange(value: String) =
        _uiState.update { it.copy(latitude = value, latitudeError = null) }

    fun onLongitudeChange(value: String) =
        _uiState.update { it.copy(longitude = value, longitudeError = null) }

    fun onPriceRangeChange(value: String) = _uiState.update { it.copy(priceRange = value) }

    fun onOpenTimeChange(value: String) =
        _uiState.update { it.copy(openTime = value, openTimeError = null) }

    fun onCloseTimeChange(value: String) =
        _uiState.update { it.copy(closeTime = value, closeTimeError = null) }

    fun onFacilitiesChange(value: String) = _uiState.update { it.copy(facilities = value) }

    fun onDescriptionChange(value: String) = _uiState.update { it.copy(description = value) }

    fun onPhotoUrlChange(value: String) = _uiState.update { it.copy(photoUrl = value) }

    /** Mengisi koordinat dari posisi perangkat saat ini. */
    fun useCurrentLocation() {
        viewModelScope.launch {
            val coordinates = AppContainer.currentLocation()
            if (coordinates == null) {
                _uiState.update {
                    it.copy(errorMessage = "Lokasi tidak tersedia. Aktifkan izin lokasi terlebih dahulu.")
                }
            } else {
                _uiState.update {
                    it.copy(
                        latitude = coordinates.latitude.toString(),
                        longitude = coordinates.longitude.toString(),
                        latitudeError = null,
                        longitudeError = null,
                        errorMessage = null,
                    )
                }
            }
        }
    }

    fun save() {
        val current = _uiState.value
        val nameError = Validators.validateName(current.name, "Nama kafe")
        val addressError = if (current.address.isBlank()) "Alamat wajib diisi" else null
        val latitudeError = Validators.validateLatitude(current.latitude)
        val longitudeError = Validators.validateLongitude(current.longitude)
        val openTimeError = Validators.validateHourMinute(current.openTime)
        val closeTimeError = Validators.validateHourMinute(current.closeTime)

        if (nameError != null || addressError != null || latitudeError != null ||
            longitudeError != null || openTimeError != null || closeTimeError != null
        ) {
            _uiState.update {
                it.copy(
                    nameError = nameError,
                    addressError = addressError,
                    latitudeError = latitudeError,
                    longitudeError = longitudeError,
                    openTimeError = openTimeError,
                    closeTimeError = closeTimeError,
                )
            }
            return
        }

        val facilityList = current.facilities
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }

            val result = if (current.isEditMode) {
                repository.updateCafe(
                    current.cafeId,
                    UpdateCafeRequest(
                        name = current.name.trim(),
                        address = current.address.trim(),
                        latitude = current.latitude.trim().toDouble(),
                        longitude = current.longitude.trim().toDouble(),
                        district = current.district.trim(),
                        priceRange = current.priceRange,
                        openTime = current.openTime.trim().ifBlank { null },
                        closeTime = current.closeTime.trim().ifBlank { null },
                        facilities = facilityList,
                        description = current.description.trim(),
                        photoUrl = current.photoUrl.trim(),
                    ),
                )
            } else {
                repository.createCafe(
                    CreateCafeRequest(
                        name = current.name.trim(),
                        address = current.address.trim(),
                        latitude = current.latitude.trim().toDouble(),
                        longitude = current.longitude.trim().toDouble(),
                        district = current.district.trim(),
                        priceRange = current.priceRange,
                        openTime = current.openTime.trim().ifBlank { null },
                        closeTime = current.closeTime.trim().ifBlank { null },
                        facilities = facilityList,
                        description = current.description.trim(),
                        photoUrl = current.photoUrl.trim(),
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
