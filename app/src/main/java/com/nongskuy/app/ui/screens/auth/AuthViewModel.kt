package com.nongskuy.app.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nongskuy.app.core.AppContainer
import com.nongskuy.app.core.Validators
import com.nongskuy.app.data.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * State halaman login.
 * Semua yang memengaruhi tampilan HANYA berasal dari objek ini.
 */
data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val showPassword: Boolean = false,
    val emailError: String? = null,
    val passwordError: String? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

/**
 * ViewModel login.
 *
 * Alur: validasi form -> panggil repository -> repository menyimpan sesi ->
 * alur `sessionState` di AppContainer berubah -> NongskuyApp otomatis
 * berpindah ke halaman utama.
 */
class LoginViewModel : ViewModel() {

    private val authRepository = AppContainer.authRepository

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, emailError = null, errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, passwordError = null, errorMessage = null) }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(showPassword = !it.showPassword) }
    }

    fun onErrorConsumed() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    /** Memvalidasi input lalu memanggil endpoint login. */
    fun submit() {
        val current = _uiState.value
        val emailError = Validators.validateEmail(current.email)
        val passwordError = if (current.password.isEmpty()) "Password wajib diisi" else null

        if (emailError != null || passwordError != null) {
            _uiState.update {
                it.copy(emailError = emailError, passwordError = passwordError)
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = authRepository.login(current.email, current.password)
            when (result) {
                is com.nongskuy.app.core.ApiResult.Success -> {
                    // Sesi sudah disimpan; cukup matikan indikator loading.
                    _uiState.update { it.copy(isLoading = false) }
                }

                is com.nongskuy.app.core.ApiResult.Failure -> {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    /** Mengisi akun demo agar proses presentasi lebih cepat. */
    fun fillDemoAccount() {
        _uiState.update {
            it.copy(email = "gardian@nongskuy.id", password = "Gardian123", emailError = null, passwordError = null)
        }
    }

    /** Mengisi akun admin demo. */
    fun fillAdminAccount() {
        _uiState.update {
            it.copy(email = "admin@nongskuy.id", password = "Admin123", emailError = null, passwordError = null)
        }
    }
}

/**
 * State halaman registrasi.
 */
data class RegisterUiState(
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val showPassword: Boolean = false,
    val nameError: String? = null,
    val emailError: String? = null,
    val phoneError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val registeredUser: User? = null,
)

/**
 * ViewModel registrasi.
 * Bila server mengembalikan sesi, pengguna langsung masuk tanpa login ulang.
 */
class RegisterViewModel : ViewModel() {

    private val authRepository = AppContainer.authRepository

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun onNameChange(value: String) =
        _uiState.update { it.copy(name = value, nameError = null, errorMessage = null) }

    fun onEmailChange(value: String) =
        _uiState.update { it.copy(email = value, emailError = null, errorMessage = null) }

    fun onPhoneChange(value: String) =
        _uiState.update { it.copy(phone = value, phoneError = null, errorMessage = null) }

    fun onPasswordChange(value: String) =
        _uiState.update { it.copy(password = value, passwordError = null, errorMessage = null) }

    fun onConfirmPasswordChange(value: String) =
        _uiState.update {
            it.copy(confirmPassword = value, confirmPasswordError = null, errorMessage = null)
        }

    fun onTogglePasswordVisibility() =
        _uiState.update { it.copy(showPassword = !it.showPassword) }

    fun submit() {
        val current = _uiState.value
        val nameError = Validators.validateName(current.name)
        val emailError = Validators.validateEmail(current.email)
        val phoneError = Validators.validatePhone(current.phone)
        val passwordError = Validators.validatePassword(current.password)
        val confirmError = Validators.validatePasswordConfirmation(
            current.password,
            current.confirmPassword,
        )

        if (nameError != null || emailError != null || phoneError != null ||
            passwordError != null || confirmError != null
        ) {
            _uiState.update {
                it.copy(
                    nameError = nameError,
                    emailError = emailError,
                    phoneError = phoneError,
                    passwordError = passwordError,
                    confirmPasswordError = confirmError,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = authRepository.register(
                name = current.name,
                email = current.email,
                password = current.password,
                phone = current.phone,
            )
            when (result) {
                is com.nongskuy.app.core.ApiResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, registeredUser = result.data) }
                }

                is com.nongskuy.app.core.ApiResult.Failure -> {
                    val fieldErrors = result.errors.associate { it.field to it.message }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message,
                            emailError = fieldErrors["email"] ?: it.emailError,
                            nameError = fieldErrors["name"] ?: it.nameError,
                            passwordError = fieldErrors["password"] ?: it.passwordError,
                        )
                    }
                }
            }
        }
    }
}
