package com.nongskuy.app.ui.screens.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nongskuy.app.core.ApiResult
import com.nongskuy.app.core.AppContainer
import com.nongskuy.app.core.Validators
import com.nongskuy.app.data.model.AdminStats
import com.nongskuy.app.data.model.CreateUserRequest
import com.nongskuy.app.data.model.UpdateUserRequest
import com.nongskuy.app.data.model.User
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// =====================================================================
// Dasbor admin
// =====================================================================

data class AdminDashboardUiState(
    val stats: AdminStats? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

/** ViewModel ringkasan statistik untuk admin. */
class AdminDashboardViewModel : ViewModel() {

    private val repository = AppContainer.userRepository

    private val _uiState = MutableStateFlow(AdminDashboardUiState())
    val uiState: StateFlow<AdminDashboardUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = repository.getAdminStats()) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isLoading = false, stats = result.data)
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.message)
                }
            }
        }
    }
}

// =====================================================================
// Manajemen pengguna
// =====================================================================

data class UserManagementUiState(
    val users: List<User> = emptyList(),
    val query: String = "",
    val roleFilter: String? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val userToDelete: User? = null,
)

/** ViewModel daftar pengguna (khusus admin). */
class UserManagementViewModel : ViewModel() {

    private val repository = AppContainer.userRepository

    private val _uiState = MutableStateFlow(UserManagementUiState())
    val uiState: StateFlow<UserManagementUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val current = _uiState.value
            when (val result = repository.getUsers(current.query, current.roleFilter)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isLoading = false, users = result.data)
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

    fun onRoleChange(role: String?) {
        _uiState.update { it.copy(roleFilter = role) }
        load()
    }

    fun requestDelete(user: User) = _uiState.update { it.copy(userToDelete = user) }

    fun cancelDelete() = _uiState.update { it.copy(userToDelete = null) }

    fun confirmDelete() {
        val user = _uiState.value.userToDelete ?: return
        _uiState.update { it.copy(userToDelete = null) }
        viewModelScope.launch {
            when (val result = repository.deleteUser(user.id)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        users = it.users.filterNot { item -> item.id == user.id },
                        infoMessage = "Akun ${user.name} berhasil dihapus",
                    )
                }

                is ApiResult.Failure -> _uiState.update { it.copy(errorMessage = result.message) }
            }
        }
    }

    fun onMessageConsumed() =
        _uiState.update { it.copy(infoMessage = null, errorMessage = null) }
}

// =====================================================================
// Form pengguna
// =====================================================================

data class UserFormUiState(
    val userId: Long = 0,
    val isEditMode: Boolean = false,
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val bio: String = "",
    val role: String = User.ROLE_USER,
    val password: String = "",
    val isActive: Boolean = true,
    val nameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val isSaved: Boolean = false,
)

/** ViewModel form tambah / ubah akun pengguna (khusus admin). */
class UserFormViewModel : ViewModel() {

    private val repository = AppContainer.userRepository

    private val _uiState = MutableStateFlow(UserFormUiState())
    val uiState: StateFlow<UserFormUiState> = _uiState.asStateFlow()

    private var loadedUserId: Long = 0

    fun prepare(userId: Long) {
        if (userId <= 0L) {
            _uiState.update { it.copy(isEditMode = false, userId = 0) }
            return
        }
        if (loadedUserId == userId) return
        loadedUserId = userId

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, isEditMode = true, userId = userId) }
            when (val result = repository.getUsers()) {
                is ApiResult.Success -> {
                    val user = result.data.firstOrNull { it.id == userId }
                    if (user == null) {
                        _uiState.update {
                            it.copy(isLoading = false, errorMessage = "Pengguna tidak ditemukan")
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                name = user.name,
                                email = user.email,
                                phone = user.phone.orEmpty(),
                                bio = user.bio.orEmpty(),
                                role = user.role,
                                isActive = user.isActive ?: true,
                            )
                        }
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

    fun onEmailChange(value: String) =
        _uiState.update { it.copy(email = value, emailError = null, errorMessage = null) }

    fun onPhoneChange(value: String) = _uiState.update { it.copy(phone = value) }

    fun onBioChange(value: String) = _uiState.update { it.copy(bio = value) }

    fun onRoleChange(value: String) = _uiState.update { it.copy(role = value) }

    fun onPasswordChange(value: String) =
        _uiState.update { it.copy(password = value, passwordError = null) }

    fun onActiveChange(value: Boolean) = _uiState.update { it.copy(isActive = value) }

    fun save() {
        val current = _uiState.value
        val nameError = Validators.validateName(current.name)
        val emailError = Validators.validateEmail(current.email)
        val passwordError = when {
            !current.isEditMode && current.password.isBlank() -> "Password wajib diisi"
            current.password.isNotBlank() -> Validators.validatePassword(current.password)
            else -> null
        }

        if (nameError != null || emailError != null || passwordError != null) {
            _uiState.update {
                it.copy(
                    nameError = nameError,
                    emailError = emailError,
                    passwordError = passwordError,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }

            val result = if (current.isEditMode) {
                repository.updateUser(
                    current.userId,
                    UpdateUserRequest(
                        name = current.name.trim(),
                        email = current.email.trim(),
                        phone = current.phone.trim(),
                        bio = current.bio.trim(),
                        role = current.role,
                        isActive = current.isActive,
                        password = current.password.takeIf { it.isNotBlank() },
                    ),
                )
            } else {
                repository.createUser(
                    CreateUserRequest(
                        name = current.name.trim(),
                        email = current.email.trim(),
                        password = current.password,
                        phone = current.phone.trim().ifBlank { null },
                        bio = current.bio.trim().ifBlank { null },
                        role = current.role,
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
}
