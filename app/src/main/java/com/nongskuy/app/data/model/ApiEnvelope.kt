package com.nongskuy.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Bentuk umum respons REST API Nongskuy.
 *
 * Server selalu mengembalikan:
 * {
 *   "success": true,
 *   "message": "OK",
 *   "data": { ... },
 *   "meta": { ... }
 * }
 */
@Serializable
data class ApiEnvelope<T>(
    val success: Boolean = false,
    val message: String = "",
    val data: T? = null,
    val meta: ApiMeta? = null,
    val errors: List<ApiFieldError> = emptyList(),
)

/** Informasi paginasi. */
@Serializable
data class ApiMeta(
    val page: Int = 1,
    val limit: Int = 10,
    val total: Int = 0,
    val totalPages: Int = 0,
    val hasNext: Boolean = false,
    val hasPrev: Boolean = false,
    val averageRating: Double? = null,
    val canManage: Boolean? = null,
    val radiusKm: Double? = null,
)

/** Kesalahan validasi dari server pada satu field. */
@Serializable
data class ApiFieldError(
    val field: String = "",
    val message: String = "",
)

/**
 * Dipakai untuk endpoint yang tidak mengembalikan data (hapus/logout).
 * Nilainya selalu null sehingga tipe JsonElement hanya sebagai penanda.
 */
typealias EmptyEnvelope = ApiEnvelope<JsonElement>

/** Permintaan login. */
@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
)

/** Permintaan registrasi akun baru. */
@Serializable
data class RegisterRequest(
    val name: String,
    val email: String,
    val password: String,
    val phone: String? = null,
    val bio: String? = null,
)

/** Permintaan pembaruan access token memakai refresh token. */
@Serializable
data class RefreshTokenRequest(
    @SerialName("refreshToken") val refreshToken: String,
)

/** Permintaan logout (mencabut refresh token di server). */
@Serializable
data class LogoutRequest(
    @SerialName("refreshToken") val refreshToken: String,
)

/** Permintaan ubah profil. */
@Serializable
data class UpdateProfileRequest(
    val name: String? = null,
    val phone: String? = null,
    val bio: String? = null,
)

/** Permintaan ubah password. */
@Serializable
data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String,
)

/** Sesi login: pengguna + pasangan token JWT. */
@Serializable
data class AuthSession(
    val user: User,
    val tokenType: String = "Bearer",
    val accessToken: String = "",
    val refreshToken: String = "",
    val expiresIn: Long = 0,
    val refreshExpiresAt: String? = null,
)
