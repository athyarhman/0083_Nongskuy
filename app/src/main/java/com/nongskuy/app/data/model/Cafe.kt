package com.nongskuy.app.data.model

import kotlinx.serialization.Serializable

/**
 * Data kafe di Yogyakarta.
 *
 * `latitude` dan `longitude` dipakai untuk fitur Location Based Service:
 * menghitung jarak kafe dari posisi pengguna lalu mengurutkan yang terdekat.
 */
@Serializable
data class Cafe(
    val id: Long = 0,
    val name: String = "",
    val address: String = "",
    val district: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val priceRange: String = PRICE_MURAH,
    val openTime: String? = null,
    val closeTime: String? = null,
    val facilities: List<String> = emptyList(),
    val description: String? = null,
    val photoUrl: String? = null,
    val ratingAvg: Double = 0.0,
    val ratingCount: Int = 0,
    val distanceKm: Double? = null,
    val createdBy: Long? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
) {
    /** Label rentang harga yang ramah dibaca. */
    val priceLabel: String
        get() = when (priceRange.uppercase()) {
            PRICE_MURAH -> "Rp < 25.000"
            PRICE_SEDANG -> "Rp 25.000 - 60.000"
            PRICE_MAHAL -> "Rp > 60.000"
            else -> "Belum diketahui"
        }

    /** Jam operasional dalam satu baris, mis. "08.00 - 22.00". */
    val openingHours: String
        get() = if (openTime != null && closeTime != null) "$openTime - $closeTime" else "Jam tidak tersedia"

    companion object {
        const val PRICE_MURAH = "MURAH"
        const val PRICE_SEDANG = "SEDANG"
        const val PRICE_MAHAL = "MAHAL"

        val priceRanges = listOf(PRICE_MURAH, PRICE_SEDANG, PRICE_MAHAL)
    }
}

/** Permintaan admin menambah kafe. */
@Serializable
data class CreateCafeRequest(
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val district: String? = null,
    val priceRange: String = Cafe.PRICE_MURAH,
    val openTime: String? = null,
    val closeTime: String? = null,
    val facilities: List<String> = emptyList(),
    val description: String? = null,
    val photoUrl: String? = null,
)

/** Permintaan admin mengubah kafe (semua field opsional). */
@Serializable
data class UpdateCafeRequest(
    val name: String? = null,
    val address: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val district: String? = null,
    val priceRange: String? = null,
    val openTime: String? = null,
    val closeTime: String? = null,
    val facilities: List<String>? = null,
    val description: String? = null,
    val photoUrl: String? = null,
)
