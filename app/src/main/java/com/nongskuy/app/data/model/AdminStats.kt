package com.nongskuy.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Ringkasan angka untuk dasbor admin.
 * Menggabungkan beberapa query agregat di server menjadi satu response.
 */
@Serializable
data class AdminStats(
    val summary: StatsSummary = StatsSummary(),
    val plansByStatus: List<PlansByStatus> = emptyList(),
    val topCafes: List<TopCafe> = emptyList(),
    val recentPlans: List<RecentPlan> = emptyList(),
)

@Serializable
data class StatsSummary(
    @SerialName("total_users") val totalUsers: Int = 0,
    @SerialName("total_cafes") val totalCafes: Int = 0,
    @SerialName("total_plans") val totalPlans: Int = 0,
    @SerialName("total_reviews") val totalReviews: Int = 0,
    @SerialName("pending_requests") val pendingRequests: Int = 0,
)

@Serializable
data class PlansByStatus(
    val status: String = "",
    val total: Int = 0,
)

@Serializable
data class TopCafe(
    val id: Long = 0,
    val name: String = "",
    val district: String? = null,
    val ratingAvg: Double = 0.0,
    val ratingCount: Int = 0,
    val planCount: Int = 0,
)

@Serializable
data class RecentPlan(
    val id: Long = 0,
    val title: String = "",
    val scheduledAt: String = "",
    val status: String = "",
    val cafeName: String? = null,
    val hostName: String? = null,
)
