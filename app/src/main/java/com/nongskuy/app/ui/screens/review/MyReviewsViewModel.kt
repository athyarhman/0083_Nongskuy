package com.nongskuy.app.ui.screens.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nongskuy.app.core.ApiResult
import com.nongskuy.app.core.AppContainer
import com.nongskuy.app.data.model.Review
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MyReviewsUiState(
    val reviews: List<Review> = emptyList(),
    val query: String = "",
    val filteredReviews: List<Review> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val editingReview: Review? = null,
    val editRating: Int = 5,
    val editComment: String = "",
    val isSaving: Boolean = false,
    val reviewToDelete: Review? = null,
) {
    /** Ulasan yang ditampilkan: hasil pencarian bila kata kunci diisi. */
    val displayedReviews: List<Review>
        get() = if (query.isBlank()) reviews else filteredReviews
}

/**
 * ViewModel halaman "Ulasan Saya".
 * Mendukung baca, cari, ubah, dan hapus ulasan milik pengguna yang sedang login.
 */
class MyReviewsViewModel : ViewModel() {

    private val repository = AppContainer.reviewRepository

    private val _uiState = MutableStateFlow(MyReviewsUiState())
    val uiState: StateFlow<MyReviewsUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = repository.getMyReviews()) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            reviews = result.data,
                            filteredReviews = if (it.query.isBlank()) {
                                result.data
                            } else {
                                it.filteredReviews
                            },
                        )
                    }
                    if (_uiState.value.query.isNotBlank()) searchReviewsNow()
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.message)
                }
            }
        }
    }

    /** Mengubah kata kunci pencarian ulasan (dijeda 400 ms agar tidak membanjiri server). */
    fun onQueryChange(value: String) {
        _uiState.update { it.copy(query = value) }
        searchJob?.cancel()
        if (value.isBlank()) {
            _uiState.update { it.copy(filteredReviews = it.reviews) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(400)
            searchReviewsNow()
        }
    }

    private suspend fun searchReviewsNow() {
        val query = _uiState.value.query.trim()
        if (query.isBlank()) {
            _uiState.update { it.copy(filteredReviews = it.reviews) }
            return
        }
        when (val result = repository.getMyReviews(query)) {
            is ApiResult.Success -> _uiState.update {
                if (it.query.trim() == query) {
                    it.copy(filteredReviews = result.data)
                } else {
                    it
                }
            }

            is ApiResult.Failure -> _uiState.update {
                if (it.query.trim() == query) {
                    it.copy(errorMessage = result.message, filteredReviews = emptyList())
                } else {
                    it
                }
            }
        }
    }

    fun startEdit(review: Review) = _uiState.update {
        it.copy(
            editingReview = review,
            editRating = review.rating,
            editComment = review.comment.orEmpty(),
        )
    }

    fun cancelEdit() = _uiState.update { it.copy(editingReview = null) }

    fun onRatingChange(rating: Int) = _uiState.update { it.copy(editRating = rating) }

    fun onCommentChange(value: String) = _uiState.update { it.copy(editComment = value) }

    fun saveEdit() {
        val review = _uiState.value.editingReview ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            when (val result = repository.updateReview(
                id = review.id,
                rating = _uiState.value.editRating,
                comment = _uiState.value.editComment,
            )) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            editingReview = null,
                            infoMessage = "Ulasan berhasil diperbarui",
                            reviews = it.reviews.map { item ->
                                if (item.id == review.id) result.data else item
                            },
                            filteredReviews = it.filteredReviews.map { item ->
                                if (item.id == review.id) result.data else item
                            },
                        )
                    }
                    if (_uiState.value.query.isNotBlank()) searchReviewsNow()
                }

                is ApiResult.Failure -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.message)
                }
            }
        }
    }

    fun requestDelete(review: Review) = _uiState.update { it.copy(reviewToDelete = review) }

    fun cancelDelete() = _uiState.update { it.copy(reviewToDelete = null) }

    fun confirmDelete() {
        val review = _uiState.value.reviewToDelete ?: return
        _uiState.update { it.copy(reviewToDelete = null) }
        viewModelScope.launch {
            when (val result = repository.deleteReview(review.id)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        reviews = it.reviews.filterNot { item -> item.id == review.id },
                        filteredReviews = it.filteredReviews.filterNot { item ->
                            item.id == review.id
                        },
                        infoMessage = "Ulasan dihapus",
                    )
                }

                is ApiResult.Failure -> _uiState.update { it.copy(errorMessage = result.message) }
            }
        }
    }

    fun onMessageConsumed() =
        _uiState.update { it.copy(infoMessage = null, errorMessage = null) }
}
