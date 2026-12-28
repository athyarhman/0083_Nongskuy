package com.nongskuy.app.data.repository

import com.nongskuy.app.core.ApiResult
import com.nongskuy.app.core.SafeApiCall
import com.nongskuy.app.data.model.Review
import com.nongskuy.app.data.model.ReviewRequest
import com.nongskuy.app.data.remote.NongskuyApi

/** Sumber data ulasan milik pengguna yang sedang login. */
class ReviewRepository(private val api: NongskuyApi) {

    suspend fun getMyReviews(query: String? = null): ApiResult<List<Review>> =
        SafeApiCall.call {
            api.getMyReviews(query = query?.trim()?.takeIf { it.isNotBlank() })
        }

    suspend fun updateReview(id: Long, rating: Int, comment: String?): ApiResult<Review> =
        SafeApiCall.call {
            api.updateReview(
                id,
                ReviewRequest(rating = rating, comment = comment?.trim()?.takeIf { it.isNotBlank() }),
            )
        }

    suspend fun deleteReview(id: Long): ApiResult<Unit> =
        SafeApiCall.action { api.deleteReview(id) }
}
