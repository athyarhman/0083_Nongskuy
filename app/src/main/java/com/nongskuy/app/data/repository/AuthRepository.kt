package com.nongskuy.app.data.repository

import android.content.Context
import android.net.Uri
import com.nongskuy.app.core.ApiResult
import com.nongskuy.app.core.SafeApiCall
import com.nongskuy.app.core.map
import com.nongskuy.app.data.local.SessionManager
import com.nongskuy.app.data.model.AuthSession
import com.nongskuy.app.data.model.ChangePasswordRequest
import com.nongskuy.app.data.model.LoginRequest
import com.nongskuy.app.data.model.LogoutRequest
import com.nongskuy.app.data.model.RegisterRequest
import com.nongskuy.app.data.model.UpdateProfileRequest
import com.nongskuy.app.data.model.User
import com.nongskuy.app.data.remote.NongskuyApi
import kotlinx.coroutines.flow.Flow
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Sumber data autentikasi.
 *
 * Tanggung jawab repository:
 *  - memanggil endpoint auth pada REST API
 *  - menyimpan / menghapus sesi pada penyimpanan lokal (DataStore)
 * sehingga ViewModel cukup berurusan dengan status UI.
 */
class AuthRepository(
    private val api: NongskuyApi,
    private val sessionManager: SessionManager,
    private val appContext: Context,
) {

    val sessionState: Flow<SessionManager.SessionState> = sessionManager.sessionState

    suspend fun login(email: String, password: String): ApiResult<User> {
        val result = SafeApiCall.call { api.login(LoginRequest(email.trim(), password)) }
        return persist(result)
    }

    suspend fun register(
        name: String,
        email: String,
        password: String,
        phone: String?,
    ): ApiResult<User> {
        val request = RegisterRequest(
            name = name.trim(),
            email = email.trim(),
            password = password,
            phone = phone?.trim()?.takeIf { it.isNotBlank() },
        )
        val result = SafeApiCall.call { api.register(request) }
        return persist(result)
    }

    /** Memuat ulang profil dari server (mis. setelah aplikasi dibuka kembali). */
    suspend fun refreshProfile(): ApiResult<User> {
        val result = SafeApiCall.call { api.getProfile() }
        result.getOrNull()?.let { sessionManager.updateUser(it) }
        return result
    }

    suspend fun updateProfile(name: String, phone: String?, bio: String?): ApiResult<User> {
        val request = UpdateProfileRequest(
            name = name.trim(),
            phone = phone?.trim()?.takeIf { it.isNotBlank() },
            bio = bio?.trim()?.takeIf { it.isNotBlank() },
        )
        val result = SafeApiCall.call { api.updateProfile(request) }
        result.getOrNull()?.let { sessionManager.updateUser(it) }
        return result
    }

    /** Mengunggah foto profil dari galeri sebagai multipart/form-data. */
    suspend fun uploadAvatar(uri: Uri): ApiResult<User> {
        val resolver = appContext.contentResolver
        val mimeType = resolver.getType(uri) ?: "image/jpeg"
        val bytes = runCatching {
            resolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()

        if (bytes == null || bytes.isEmpty()) {
            return ApiResult.Failure("Gagal membaca file gambar yang dipilih")
        }

        val extension = when {
            mimeType.contains("png") -> "png"
            mimeType.contains("webp") -> "webp"
            else -> "jpg"
        }
        val part = MultipartBody.Part.createFormData(
            name = "avatar",
            filename = "avatar.$extension",
            body = bytes.toRequestBody(mimeType.toMediaTypeOrNull()),
        )

        val result = SafeApiCall.call { api.uploadAvatar(part) }
        result.getOrNull()?.let { sessionManager.updateUser(it) }
        return result
    }

    suspend fun changePassword(currentPassword: String, newPassword: String): ApiResult<Unit> {
        val result = SafeApiCall.action {
            api.changePassword(ChangePasswordRequest(currentPassword, newPassword))
        }
        if (result.isSuccess) {
            // Server mencabut semua sesi; pengguna harus login ulang.
            sessionManager.clear()
        }
        return result
    }

    /**
     * Logout: cabut refresh token di server lalu bersihkan penyimpanan lokal.
     * Kegagalan jaringan tidak menghalangi logout lokal.
     */
    suspend fun logout() {
        val refreshToken = sessionManager.refreshToken()
        if (!refreshToken.isNullOrBlank()) {
            runCatching { api.logout(LogoutRequest(refreshToken)) }
        }
        sessionManager.clear()
    }

    private suspend fun persist(result: ApiResult<AuthSession>): ApiResult<User> {
        val session = result.getOrNull()
        if (session != null) {
            sessionManager.saveSession(session)
        }
        return result.map { it.user }
    }
}
