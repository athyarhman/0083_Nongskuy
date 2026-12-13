package com.nongskuy.app.data.model

import kotlinx.serialization.Serializable

/**
 * Ulasan pengguna terhadap sebuah kafe.
 * Satu pengguna hanya boleh memiliki satu ulasan per kafe (aturan server).
 */
@Serializable
data class Review(
    val id: Long = 0,
    val cafeId: Long = 0,
    val cafeName: String? = null,
    val planId: Long? = null,
    val userId: Long = 0,
    val userName: String? = null,
    val userAvatarUrl: String? = null,
    val rating: Int = 0,
    val comment: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

/** Permintaan membuat / mengubah ulasan. */
@Serializable
data class ReviewRequest(
    val rating: Int,
    val comment: String? = null,
    val planId: Long? = null,
)
