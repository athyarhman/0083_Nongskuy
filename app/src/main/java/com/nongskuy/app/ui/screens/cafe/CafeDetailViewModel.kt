package com.nongskuy.app.ui.screens.cafe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nongskuy.app.core.ApiResult
import com.nongskuy.app.core.AppContainer
import com.nongskuy.app.data.model.Cafe
import com.nongskuy.app.data.model.Review
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CafeDetailUiState(
    val cafe: Cafe? = null,
    val reviews: List<Review> = emptyList(),
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val isAdmin: Boolean = false,
    val currentUserId: Long = 0,
    val reviewRating: Int = 5,
    val reviewComment: String = "",
    val reviewError: String? = null,
    val isDeleting: Boolean = false,
) {
    /** Pengguna hanya boleh menulis satu ulasan per kafe. */
    val hasReviewed: Boolean
        get() = currentUserId != 0L && reviews.any { it.userId == currentUserId }
}

/**
 * ViewModel detail kafe: memuat detail kafe + ulasannya secara paralel,
 * lalu menyediakan aksi tambah dan hapus ulasan.
 */
class CafeDetailViewModel : ViewModel() {

    private val cafeRepository = AppContainer.cafeRepository
    private val sessionManager = AppContainer.sessionManager

    private val _uiState = MutableStateFlow(CafeDetailUiState())
    val uiState: StateFlow<CafeDetailUiState> = _uiState.asStateFlow()

    private var loadedCafeId: Long = 0

    init {
        viewModelScope.launch {
            sessionManager.currentUser.collect { user ->
                _uiState.update {
                    it.copy(
                        isAdmin = user?.isAdmin == true,
                        currentUserId = user?.id ?: 0L,
                    )
                }
            }
        }
    }

    fun load(cafeId: Long, force: Boolean = false) {
        if (!force && loadedCafeId == cafeId && _uiState.value.cafe != null) return
        loadedCafeId = cafeId

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val location = AppContainer.lastKnownLocation()
            val cafeDeferred = async { cafeRepository.getCafeDetail(cafeId, location) }
            val reviewsDeferred = async { cafeRepository.getReviews(cafeId) }

            val cafeResult = cafeDeferred.await()
            val reviewsResult = reviewsDeferred.await()

            if (cafeResult is ApiResult.Failure) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = cafeResult.message)
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    cafe = cafeResult.getOrNull() ?: it.cafe,
                    reviews = reviewsResult.getOrNull() ?: it.reviews,
                    errorMessage = (reviewsResult as? ApiResult.Failure)?.message,
                )
            }
        }
    }

    fun onRatingChange(rating: Int) =
        _uiState.update { it.copy(reviewRating = rating, reviewError = null) }

    fun onCommentChange(value: String) =
        _uiState.update { it.copy(reviewComment = value, reviewError = null) }

    fun submitReview() {
        val current = _uiState.value
        val cafe = current.cafe ?: return

        if (current.reviewComment.length > 500) {
            _uiState.update { it.copy(reviewError = "Komentar maksimal 500 karakter") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, reviewError = null) }
            val result = cafeRepository.createReview(
                cafeId = cafe.id,
                rating = current.reviewRating,
                comment = current.reviewComment,
            )
            when (result) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            reviewComment = "",
                            reviewRating = 5,
                            infoMessage = "Ulasan berhasil dikirim",
                            reviews = listOf(result.data) + it.reviews,
                        )
                    }
                    load(cafe.id, force = true)
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isSubmitting = false, reviewError = result.message)
                }
            }
        }
    }

    fun deleteReview(reviewId: Long) {
        val cafeId = _uiState.value.cafe?.id ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true) }
            when (val result = AppContainer.reviewRepository.deleteReview(reviewId)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isDeleting = false,
                            infoMessage = "Ulasan dihapus",
                            reviews = it.reviews.filterNot { review -> review.id == reviewId },
                        )
                    }
                    load(cafeId, force = true)
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isDeleting = false, reviewError = result.message)
                }
            }
        }
    }

    fun onMessageConsumed() =
        _uiState.update { it.copy(infoMessage = null, errorMessage = null) }
}
