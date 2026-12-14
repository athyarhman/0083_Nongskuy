package com.nongskuy.app.data.repository

import com.nongskuy.app.core.ApiResult
import com.nongskuy.app.core.Coordinates
import com.nongskuy.app.core.SafeApiCall
import com.nongskuy.app.data.model.Cafe
import com.nongskuy.app.data.model.CreateCafeRequest
import com.nongskuy.app.data.model.Review
import com.nongskuy.app.data.model.ReviewRequest
import com.nongskuy.app.data.model.UpdateCafeRequest
import com.nongskuy.app.data.remote.NongskuyApi

/**
 * Sumber data kafe.
 * Mencakup seluruh operasi CRUDS (Create, Read, Update, Delete, Search)
 * serta mengambil ulasan sebuah kafe.
 */
class CafeRepository(private val api: NongskuyApi) {

    /**
     * Daftar kafe dengan pencarian dan filter.
     *
     * @param query kata kunci nama/alamat/distrik
     * @param priceRange MURAH / SEDANG / MAHAL (null = semua)
     * @param sort name | rating | distance | newest
     * @param origin posisi pengguna; bila ada, server menghitung distanceKm
     */
    suspend fun getCafes(
        query: String? = null,
        priceRange: String? = null,
        sort: String = "name",
        origin: Coordinates? = null,
        page: Int = 1,
        limit: Int = 50,
    ): ApiResult<List<Cafe>> = SafeApiCall.call {
        api.getCafes(
            query = query?.trim()?.takeIf { it.isNotBlank() },
            priceRange = priceRange,
            sort = sort,
            latitude = origin?.latitude,
            longitude = origin?.longitude,
            page = page,
            limit = limit,
        )
    }

    /** Kafe dalam radius tertentu, terdekat lebih dulu. */
    suspend fun getNearbyCafes(
        origin: Coordinates,
        radiusKm: Double = 25.0,
        limit: Int = 20,
    ): ApiResult<List<Cafe>> = SafeApiCall.call {
        api.getNearbyCafes(
            latitude = origin.latitude,
            longitude = origin.longitude,
            radiusKm = radiusKm,
            limit = limit,
        )
    }

    suspend fun getCafeDetail(id: Long, origin: Coordinates? = null): ApiResult<Cafe> =
        SafeApiCall.call {
            api.getCafeDetail(id = id, latitude = origin?.latitude, longitude = origin?.longitude)
        }

    suspend fun createCafe(request: CreateCafeRequest): ApiResult<Cafe> =
        SafeApiCall.call { api.createCafe(request) }

    suspend fun updateCafe(id: Long, request: UpdateCafeRequest): ApiResult<Cafe> =
        SafeApiCall.call { api.updateCafe(id, request) }

    suspend fun deleteCafe(id: Long): ApiResult<Unit> = SafeApiCall.action { api.deleteCafe(id) }

    suspend fun getReviews(cafeId: Long, query: String? = null): ApiResult<List<Review>> =
        SafeApiCall.call {
            api.getCafeReviews(cafeId, query?.trim()?.takeIf { it.isNotBlank() })
        }

    suspend fun createReview(cafeId: Long, rating: Int, comment: String?): ApiResult<Review> =
        SafeApiCall.call {
            api.createReview(
                cafeId,
                ReviewRequest(rating = rating, comment = comment?.trim()?.takeIf { it.isNotBlank() }),
            )
        }
}
