package com.nongskuy.app.data.repository

import com.nongskuy.app.core.ApiResult
import com.nongskuy.app.core.SafeApiCall
import com.nongskuy.app.data.model.AdminStats
import com.nongskuy.app.data.model.CreateUserRequest
import com.nongskuy.app.data.model.UpdateUserRequest
import com.nongskuy.app.data.model.User
import com.nongskuy.app.data.remote.NongskuyApi

/**
 * Sumber data untuk fitur admin: manajemen akun pengguna dan ringkasan dasbor.
 * Endpoint terkait hanya dapat diakses oleh pengguna dengan peran ADMIN.
 */
class UserRepository(private val api: NongskuyApi) {

    suspend fun getUsers(query: String? = null, role: String? = null): ApiResult<List<User>> =
        SafeApiCall.call { api.getUsers(query?.trim()?.takeIf { it.isNotBlank() }, role) }

    suspend fun createUser(request: CreateUserRequest): ApiResult<User> =
        SafeApiCall.call { api.createUser(request) }

    suspend fun updateUser(id: Long, request: UpdateUserRequest): ApiResult<User> =
        SafeApiCall.call { api.updateUser(id, request) }

    suspend fun deleteUser(id: Long): ApiResult<Unit> = SafeApiCall.action { api.deleteUser(id) }

    suspend fun getAdminStats(): ApiResult<AdminStats> = SafeApiCall.call { api.getAdminStats() }
}
