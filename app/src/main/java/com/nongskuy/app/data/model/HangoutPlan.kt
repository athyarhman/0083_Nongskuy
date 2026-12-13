package com.nongskuy.app.data.model

import kotlinx.serialization.Serializable

/**
 * Rencana nongkrong yang dibuat pengguna di sebuah kafe.
 *
 * `approvedCount` dihitung server dari tabel peserta sehingga UI tidak perlu
 * menghitung ulang. `myParticipantStatus` menunjukkan status pengguna yang
 * sedang login pada rencana ini (null bila belum mengajukan).
 */
@Serializable
data class HangoutPlan(
    val id: Long = 0,
    val title: String = "",
    val description: String? = null,
    val scheduledAt: String = "",
    val maxParticipants: Int = 4,
    val approvedCount: Int = 0,
    val status: String = STATUS_OPEN,
    val genderPreference: String = "ANY",
    val hostId: Long = 0,
    val hostName: String? = null,
    val hostAvatarUrl: String? = null,
    val hostRating: Double? = null,
    val cafeId: Long = 0,
    val cafeName: String? = null,
    val cafeAddress: String? = null,
    val cafePhotoUrl: String? = null,
    val cafeLatitude: Double? = null,
    val cafeLongitude: Double? = null,
    val cafeFacilities: List<String> = emptyList(),
    val distanceKm: Double? = null,
    val isHost: Boolean = false,
    val myParticipantStatus: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
) {
    /** Sisa kuota peserta (tidak pernah negatif). */
    val remainingSlots: Int get() = (maxParticipants - approvedCount).coerceAtLeast(0)

    val isOpen: Boolean get() = status.equals(STATUS_OPEN, ignoreCase = true)

    /** Status pengguna saat ini: "HOST", "PENDING", "APPROVED", "REJECTED", atau null. */
    val myStatus: String?
        get() = if (isHost) "HOST" else myParticipantStatus

    companion object {
        const val STATUS_OPEN = "OPEN"
        const val STATUS_FULL = "FULL"
        const val STATUS_CANCELLED = "CANCELLED"
        const val STATUS_COMPLETED = "COMPLETED"

        const val GENDER_ANY = "ANY"
        const val GENDER_PRIA = "PRIA"
        const val GENDER_WANITA = "WANITA"

        val statuses = listOf(STATUS_OPEN, STATUS_FULL, STATUS_CANCELLED, STATUS_COMPLETED)
        val genderPreferences = listOf(GENDER_ANY, GENDER_PRIA, GENDER_WANITA)
    }
}

/** Permintaan membuat rencana nongkrong. */
@Serializable
data class CreatePlanRequest(
    val title: String,
    val cafeId: Long,
    val scheduledAt: String,
    val maxParticipants: Int,
    val description: String? = null,
    val genderPreference: String = HangoutPlan.GENDER_ANY,
)

/** Permintaan mengubah rencana nongkrong. */
@Serializable
data class UpdatePlanRequest(
    val title: String? = null,
    val cafeId: Long? = null,
    val scheduledAt: String? = null,
    val maxParticipants: Int? = null,
    val description: String? = null,
    val genderPreference: String? = null,
    val status: String? = null,
)

/** Permintaan mengubah status rencana. */
@Serializable
data class UpdatePlanStatusRequest(val status: String)

/** Permintaan bergabung ke rencana nongkrong. */
@Serializable
data class JoinPlanRequest(val note: String? = null)

/** Permintaan menyetujui / menolak peserta. */
@Serializable
data class ParticipantStatusRequest(val status: String)
