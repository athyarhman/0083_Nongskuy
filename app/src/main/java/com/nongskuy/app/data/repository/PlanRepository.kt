package com.nongskuy.app.data.repository

import com.nongskuy.app.core.ApiResult
import com.nongskuy.app.core.Coordinates
import com.nongskuy.app.core.SafeApiCall
import com.nongskuy.app.data.model.CreatePlanRequest
import com.nongskuy.app.data.model.HangoutPlan
import com.nongskuy.app.data.model.JoinPlanRequest
import com.nongskuy.app.data.model.ParticipantStatusRequest
import com.nongskuy.app.data.model.PlanParticipant
import com.nongskuy.app.data.model.UpdatePlanRequest
import com.nongskuy.app.data.model.UpdatePlanStatusRequest
import com.nongskuy.app.data.remote.NongskuyApi

/**
 * Sumber data rencana nongkrong beserta peserta.
 *
 * Satu repository menangani dua entitas yang saling terhubung karena
 * operasi peserta selalu berada dalam konteks sebuah rencana.
 */
class PlanRepository(private val api: NongskuyApi) {

    suspend fun getPlans(
        query: String? = null,
        status: String? = null,
        cafeId: Long? = null,
        mine: Boolean = false,
        joined: Boolean = false,
        upcoming: Boolean = false,
        sort: String = "soonest",
        origin: Coordinates? = null,
        page: Int = 1,
        limit: Int = 50,
    ): ApiResult<List<HangoutPlan>> = SafeApiCall.call {
        api.getPlans(
            query = query?.trim()?.takeIf { it.isNotBlank() },
            status = status,
            cafeId = cafeId,
            mine = mine.takeIf { it },
            joined = joined.takeIf { it },
            upcoming = upcoming.takeIf { it },
            sort = sort,
            latitude = origin?.latitude,
            longitude = origin?.longitude,
            page = page,
            limit = limit,
        )
    }

    suspend fun getPlanDetail(id: Long, origin: Coordinates? = null): ApiResult<HangoutPlan> =
        SafeApiCall.call {
            api.getPlanDetail(id = id, latitude = origin?.latitude, longitude = origin?.longitude)
        }

    suspend fun createPlan(request: CreatePlanRequest): ApiResult<HangoutPlan> =
        SafeApiCall.call { api.createPlan(request) }

    suspend fun updatePlan(id: Long, request: UpdatePlanRequest): ApiResult<HangoutPlan> =
        SafeApiCall.call { api.updatePlan(id, request) }

    suspend fun deletePlan(id: Long): ApiResult<Unit> = SafeApiCall.action { api.deletePlan(id) }

    suspend fun updateStatus(id: Long, status: String): ApiResult<HangoutPlan> =
        SafeApiCall.call { api.updatePlanStatus(id, UpdatePlanStatusRequest(status)) }

    suspend fun getParticipants(
        planId: Long,
        query: String? = null,
    ): ApiResult<List<PlanParticipant>> = SafeApiCall.call {
        api.getParticipants(planId, query?.trim()?.takeIf { it.isNotBlank() })
    }

    suspend fun joinPlan(planId: Long, note: String?): ApiResult<PlanParticipant> =
        SafeApiCall.call {
            api.joinPlan(planId, JoinPlanRequest(note?.trim()?.takeIf { it.isNotBlank() }))
        }

    suspend fun approveParticipant(planId: Long, participantId: Long): ApiResult<PlanParticipant> =
        SafeApiCall.call {
            api.updateParticipantStatus(planId, participantId, ParticipantStatusRequest("APPROVED"))
        }

    suspend fun rejectParticipant(planId: Long, participantId: Long): ApiResult<PlanParticipant> =
        SafeApiCall.call {
            api.updateParticipantStatus(planId, participantId, ParticipantStatusRequest("REJECTED"))
        }

    suspend fun removeParticipant(planId: Long, participantId: Long): ApiResult<Unit> =
        SafeApiCall.action { api.removeParticipant(planId, participantId) }
}
