package com.nongskuy.app.data.model

import kotlinx.serialization.Serializable

/**
 * Peserta sebuah rencana nongkrong.
 *
 * Alur status: PENDING (mengajukan) -> APPROVED / REJECTED oleh host.
 * Peserta yang keluar akan dihapus barisnya oleh server.
 */
@Serializable
data class PlanParticipant(
    val id: Long = 0,
    val planId: Long = 0,
    val planTitle: String? = null,
    val planScheduledAt: String? = null,
    val cafeName: String? = null,
    val userId: Long = 0,
    val userName: String? = null,
    val userEmail: String? = null,
    val userAvatarUrl: String? = null,
    val userBio: String? = null,
    val status: String = STATUS_PENDING,
    val note: String? = null,
    val joinedAt: String? = null,
) {
    val isPending: Boolean get() = status.equals(STATUS_PENDING, ignoreCase = true)
    val isApproved: Boolean get() = status.equals(STATUS_APPROVED, ignoreCase = true)

    companion object {
        const val STATUS_PENDING = "PENDING"
        const val STATUS_APPROVED = "APPROVED"
        const val STATUS_REJECTED = "REJECTED"
        const val STATUS_LEFT = "LEFT"
    }
}
