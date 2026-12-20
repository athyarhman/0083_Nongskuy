package com.nongskuy.app.ui.screens.profile

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nongskuy.app.core.ApiResult
import com.nongskuy.app.core.AppContainer
import com.nongskuy.app.core.Validators
import com.nongskuy.app.data.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val user: User? = null,
    val isLoading: Boolean = true,
    val isUploading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
)

/**
 * ViewModel profil pengguna.
 * Menangani pemuatan profil, pembaruan foto, dan logout.
 */
class ProfileViewModel : ViewModel() {

    private val authRepository = AppContainer.authRepository
    private val sessionManager = AppContainer.sessionManager

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sessionManager.currentUser.collect { user ->
                _uiState.update { it.copy(user = user, isLoading = false) }
            }
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val result = authRepository.refreshProfile()
            if (result is ApiResult.Failure) {
                _uiState.update { it.copy(errorMessage = result.message, isLoading = false) }
            }
        }
    }

    /** Mengunggah foto profil yang dipilih dari galeri. */
    fun uploadAvatar(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isUploading = true, errorMessage = null) }
            when (val result = authRepository.uploadAvatar(uri)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        isUploading = false,
                        user = result.data,
                        infoMessage = "Foto profil berhasil diperbarui",
                    )
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isUploading = false, errorMessage = result.message)
                }
            }
        }
    }

    fun changePassword(currentPassword: String, newPassword: String, onDone: (String) -> Unit) {
        val passwordError = Validators.validatePassword(newPassword)
        if (passwordError != null) {
            onDone(passwordError)
            return
        }
        viewModelScope.launch {
            when (val result = authRepository.changePassword(currentPassword, newPassword)) {
                is ApiResult.Success -> onDone("Password berhasil diubah. Silakan login kembali.")
                is ApiResult.Failure -> onDone(result.message)
            }
        }
    }

    fun logout() {
        viewModelScope.launch { authRepository.logout() }
    }

    fun onMessageConsumed() =
        _uiState.update { it.copy(infoMessage = null, errorMessage = null) }
}

data class ProfileEditUiState(
    val name: String = "",
    val phone: String = "",
    val bio: String = "",
    val nameError: String? = null,
    val phoneError: String? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val isSaved: Boolean = false,
)

/** ViewModel form ubah profil. */
class ProfileEditViewModel : ViewModel() {

    private val authRepository = AppContainer.authRepository
    private val sessionManager = AppContainer.sessionManager

    private val _uiState = MutableStateFlow(ProfileEditUiState())
    val uiState: StateFlow<ProfileEditUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sessionManager.currentUser.collect { user ->
                if (user != null && !_uiState.value.isSaving && !_uiState.value.isSaved) {
                    _uiState.update {
                        it.copy(
                            name = it.name.ifBlank { user.name },
                            phone = it.phone.ifBlank { user.phone.orEmpty() },
                            bio = it.bio.ifBlank { user.bio.orEmpty() },
                            isLoading = false,
                        )
                    }
                }
            }
        }
    }

    fun onNameChange(value: String) =
        _uiState.update { it.copy(name = value, nameError = null, errorMessage = null) }

    fun onPhoneChange(value: String) =
        _uiState.update { it.copy(phone = value, phoneError = null, errorMessage = null) }

    fun onBioChange(value: String) = _uiState.update { it.copy(bio = value) }

    fun save() {
        val current = _uiState.value
        val nameError = Validators.validateName(current.name)
        val phoneError = Validators.validatePhone(current.phone)

        if (nameError != null || phoneError != null) {
            _uiState.update { it.copy(nameError = nameError, phoneError = phoneError) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            when (val result = authRepository.updateProfile(
                name = current.name,
                phone = current.phone,
                bio = current.bio,
            )) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isSaving = false, isSaved = true)
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.message)
                }
            }
        }
    }
}
