package com.nongskuy.app.data.remote

import com.nongskuy.app.data.model.AdminStats
import com.nongskuy.app.data.model.ApiEnvelope
import com.nongskuy.app.data.model.AuthSession
import com.nongskuy.app.data.model.Cafe
import com.nongskuy.app.data.model.ChangePasswordRequest
import com.nongskuy.app.data.model.CreateCafeRequest
import com.nongskuy.app.data.model.CreatePlanRequest
import com.nongskuy.app.data.model.CreateUserRequest
import com.nongskuy.app.data.model.EmptyEnvelope
import com.nongskuy.app.data.model.HangoutPlan
import com.nongskuy.app.data.model.JoinPlanRequest
import com.nongskuy.app.data.model.LoginRequest
import com.nongskuy.app.data.model.LogoutRequest
import com.nongskuy.app.data.model.ParticipantStatusRequest
import com.nongskuy.app.data.model.PlanParticipant
import com.nongskuy.app.data.model.RefreshTokenRequest
import com.nongskuy.app.data.model.RegisterRequest
import com.nongskuy.app.data.model.Review
import com.nongskuy.app.data.model.ReviewRequest
import com.nongskuy.app.data.model.UpdateCafeRequest
import com.nongskuy.app.data.model.UpdatePlanRequest
import com.nongskuy.app.data.model.UpdatePlanStatusRequest
import com.nongskuy.app.data.model.UpdateProfileRequest
import com.nongskuy.app.data.model.UpdateUserRequest
import com.nongskuy.app.data.model.User
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Seluruh endpoint REST API Nongskuy.
 *
 * Semua fungsi `suspend` sehingga pemanggilannya mudah dibungkus di
 * viewModelScope dan tidak pernah memblokir thread UI.
 */
interface NongskuyApi {

    // ================= AUTENTIKASI =================

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): ApiEnvelope<AuthSession>

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): ApiEnvelope<AuthSession>

    @POST("auth/refresh")
    suspend fun refreshToken(@Body body: RefreshTokenRequest): ApiEnvelope<AuthSession>

    @POST("auth/logout")
    suspend fun logout(@Body body: LogoutRequest): EmptyEnvelope

    @GET("auth/me")
    suspend fun getProfile(): ApiEnvelope<User>

    @PATCH("auth/me")
    suspend fun updateProfile(@Body body: UpdateProfileRequest): ApiEnvelope<User>

    @Multipart
    @POST("auth/me/avatar")
    suspend fun uploadAvatar(@Part avatar: MultipartBody.Part): ApiEnvelope<User>

    @POST("auth/change-password")
    suspend fun changePassword(@Body body: ChangePasswordRequest): EmptyEnvelope

    // ================= KAFE =================

    @GET("cafes")
    suspend fun getCafes(
        @Query("q") query: String? = null,
        @Query("priceRange") priceRange: String? = null,
        @Query("district") district: String? = null,
        @Query("sort") sort: String = "name",
        @Query("lat") latitude: Double? = null,
        @Query("lng") longitude: Double? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 50,
    ): ApiEnvelope<List<Cafe>>

    @GET("cafes/nearby")
    suspend fun getNearbyCafes(
        @Query("lat") latitude: Double,
        @Query("lng") longitude: Double,
        @Query("radiusKm") radiusKm: Double = 25.0,
        @Query("limit") limit: Int = 20,
    ): ApiEnvelope<List<Cafe>>

    @GET("cafes/{id}")
    suspend fun getCafeDetail(
        @Path("id") id: Long,
        @Query("lat") latitude: Double? = null,
        @Query("lng") longitude: Double? = null,
    ): ApiEnvelope<Cafe>

    @POST("cafes")
    suspend fun createCafe(@Body body: CreateCafeRequest): ApiEnvelope<Cafe>

    @PUT("cafes/{id}")
    suspend fun updateCafe(
        @Path("id") id: Long,
        @Body body: UpdateCafeRequest,
    ): ApiEnvelope<Cafe>

    @DELETE("cafes/{id}")
    suspend fun deleteCafe(@Path("id") id: Long): EmptyEnvelope

    // ================= RENCANA NONGKRONG =================

    @GET("plans")
    suspend fun getPlans(
        @Query("q") query: String? = null,
        @Query("status") status: String? = null,
        @Query("cafeId") cafeId: Long? = null,
        @Query("mine") mine: Boolean? = null,
        @Query("joined") joined: Boolean? = null,
        @Query("upcoming") upcoming: Boolean? = null,
        @Query("sort") sort: String = "soonest",
        @Query("lat") latitude: Double? = null,
        @Query("lng") longitude: Double? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 50,
    ): ApiEnvelope<List<HangoutPlan>>

    @GET("plans/{id}")
    suspend fun getPlanDetail(
        @Path("id") id: Long,
        @Query("lat") latitude: Double? = null,
        @Query("lng") longitude: Double? = null,
    ): ApiEnvelope<HangoutPlan>

    @POST("plans")
    suspend fun createPlan(@Body body: CreatePlanRequest): ApiEnvelope<HangoutPlan>

    @PUT("plans/{id}")
    suspend fun updatePlan(
        @Path("id") id: Long,
        @Body body: UpdatePlanRequest,
    ): ApiEnvelope<HangoutPlan>

    @DELETE("plans/{id}")
    suspend fun deletePlan(@Path("id") id: Long): EmptyEnvelope

    @PATCH("plans/{id}/status")
    suspend fun updatePlanStatus(
        @Path("id") id: Long,
        @Body body: UpdatePlanStatusRequest,
    ): ApiEnvelope<HangoutPlan>

    // ================= PESERTA =================

    @GET("plans/{id}/participants")
    suspend fun getParticipants(
        @Path("id") planId: Long,
        @Query("q") query: String? = null,
    ): ApiEnvelope<List<PlanParticipant>>

    @POST("plans/{id}/participants")
    suspend fun joinPlan(
        @Path("id") planId: Long,
        @Body body: JoinPlanRequest,
    ): ApiEnvelope<PlanParticipant>

    @PATCH("plans/{id}/participants/{participantId}")
    suspend fun updateParticipantStatus(
        @Path("id") planId: Long,
        @Path("participantId") participantId: Long,
        @Body body: ParticipantStatusRequest,
    ): ApiEnvelope<PlanParticipant>

    @DELETE("plans/{id}/participants/{participantId}")
    suspend fun removeParticipant(
        @Path("id") planId: Long,
        @Path("participantId") participantId: Long,
    ): EmptyEnvelope

    // ================= ULASAN =================

    @GET("cafes/{id}/reviews")
    suspend fun getCafeReviews(
        @Path("id") cafeId: Long,
        @Query("q") query: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 50,
    ): ApiEnvelope<List<Review>>

    @POST("cafes/{id}/reviews")
    suspend fun createReview(
        @Path("id") cafeId: Long,
        @Body body: ReviewRequest,
    ): ApiEnvelope<Review>

    @GET("reviews/me")
    suspend fun getMyReviews(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 50,
        @Query("q") query: String? = null,
    ): ApiEnvelope<List<Review>>

    @PUT("reviews/{id}")
    suspend fun updateReview(
        @Path("id") id: Long,
        @Body body: ReviewRequest,
    ): ApiEnvelope<Review>

    @DELETE("reviews/{id}")
    suspend fun deleteReview(@Path("id") id: Long): EmptyEnvelope

    // ================= MANAJEMEN PENGGUNA (ADMIN) =================

    @GET("users")
    suspend fun getUsers(
        @Query("q") query: String? = null,
        @Query("role") role: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 50,
    ): ApiEnvelope<List<User>>

    @POST("users")
    suspend fun createUser(@Body body: CreateUserRequest): ApiEnvelope<User>

    @PUT("users/{id}")
    suspend fun updateUser(
        @Path("id") id: Long,
        @Body body: UpdateUserRequest,
    ): ApiEnvelope<User>

    @DELETE("users/{id}")
    suspend fun deleteUser(@Path("id") id: Long): EmptyEnvelope

    // ================= DASBOR =================

    @GET("stats/summary")
    suspend fun getAdminStats(): ApiEnvelope<AdminStats>
}
