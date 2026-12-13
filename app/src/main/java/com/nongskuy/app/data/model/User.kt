package com.nongskuy.app.data.model

import kotlinx.serialization.Serializable

/**
 * Pengguna aplikasi.
 *
 * Field `role` menentukan tampilan UI:
 *  - ADMIN : dapat mengelola data kafe dan akun pengguna
 *  - USER  : dapat membuat rencana nongkrong, mengajukan bergabung, dan menulis ulasan
 */
@Serializable
data class User(
    val id: Long = 0,
    val name: String = "",
    val email: String = "",
    val phone: String? = null,
    val bio: String? = null,
    val avatarUrl: String? = null,
    val role: String = ROLE_USER,
    val createdAt: String? = null,
    val isActive: Boolean? = null,
) {
    val isAdmin: Boolean get() = role.equals(ROLE_ADMIN, ignoreCase = true)

    companion object {
        const val ROLE_ADMIN = "ADMIN"
        const val ROLE_USER = "USER"
    }
}

/** Permintaan admin membuat akun baru. */
@Serializable
data class CreateUserRequest(
    val name: String,
    val email: String,
    val password: String,
    val phone: String? = null,
    val bio: String? = null,
    val role: String = User.ROLE_USER,
)

/** Permintaan admin mengubah akun. Semua field opsional. */
@Serializable
data class UpdateUserRequest(
    val name: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val bio: String? = null,
    val role: String? = null,
    val isActive: Boolean? = null,
    val password: String? = null,
)
