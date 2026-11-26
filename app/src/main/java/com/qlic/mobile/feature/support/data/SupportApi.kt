package com.qlic.mobile.feature.support.data

import com.qlic.mobile.core.network.ApiResult
import com.qlic.mobile.core.network.apiCall
import com.qlic.mobile.feature.support.domain.Incident
import com.qlic.mobile.feature.support.domain.IncidentProgress
import com.qlic.mobile.feature.support.domain.IncidentState
import com.qlic.mobile.feature.support.domain.RegisterIncidentInput
import com.qlic.mobile.feature.support.domain.SupportRepository
import com.qlic.mobile.feature.support.domain.TechnicalVisit
import com.qlic.mobile.feature.support.domain.TechnicalVisitInput
import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

data class RegisterIncidentDto(
    @SerializedName("description") val description: String,
    @SerializedName("deviceId") val deviceId: String?,
    @SerializedName("waterPointId") val waterPointId: String?,
    @SerializedName("alertId") val alertId: String?,
)

data class IncidentDto(
    @SerializedName("id") val id: String,
    @SerializedName("description") val description: String,
    @SerializedName("deviceId") val deviceId: String?,
    @SerializedName("state") val state: String,
    @SerializedName("registeredAt") val registeredAt: String,
    @SerializedName("resolution") val resolution: String?,
    @SerializedName("waterPointId") val waterPointId: String?,
    @SerializedName("alertId") val alertId: String?,
    @SerializedName("technicalVisit") val technicalVisit: TechnicalVisitDto?,
)

data class TechnicalVisitDto(
    @SerializedName("preferredDate") val preferredDate: String,
    @SerializedName("fromTime") val fromTime: String,
    @SerializedName("toTime") val toTime: String,
    @SerializedName("technicianName") val technicianName: String?,
    @SerializedName("scheduledAt") val scheduledAt: String?,
)

data class RequestVisitDto(
    @SerializedName("preferredDate") val preferredDate: String,
    @SerializedName("fromTime") val fromTime: String,
    @SerializedName("toTime") val toTime: String,
    @SerializedName("notes") val notes: String?,
)

data class IncidentProgressDto(
    @SerializedName("id") val id: String,
    @SerializedName("toState") val toState: String,
    @SerializedName("occurredAt") val occurredAt: String,
    @SerializedName("detail") val detail: String?,
)

interface SupportApi {
    @GET("api/v1/incidents")
    suspend fun getIncidents(): Response<List<IncidentDto>>

    @POST("api/v1/incidents")
    suspend fun registerIncident(@Body request: RegisterIncidentDto): Response<IncidentDto>

    @GET("api/v1/incidents/{id}")
    suspend fun getIncident(@Path("id") id: String): Response<IncidentDto>

    @GET("api/v1/incidents/{id}/history")
    suspend fun getHistory(@Path("id") id: String): Response<List<IncidentProgressDto>>

    @POST("api/v1/incidents/{id}/technical-visit")
    suspend fun requestVisit(@Path("id") id: String, @Body request: RequestVisitDto): Response<IncidentDto>
}

class SupportRepositoryImpl(private val api: SupportApi) : SupportRepository {
    override suspend fun getIncidents(): ApiResult<List<Incident>> =
        apiCall { api.getIncidents() }.mapResult { list -> list.map { it.toDomain() } }

    override suspend fun registerIncident(input: RegisterIncidentInput): ApiResult<Incident> =
        apiCall {
            api.registerIncident(RegisterIncidentDto(input.description, input.deviceId, input.waterPointId, input.alertId))
        }.mapResult { it.toDomain() }

    override suspend fun getIncident(id: String): ApiResult<Incident> =
        apiCall { api.getIncident(id) }.mapResult { it.toDomain() }

    override suspend fun getHistory(id: String): ApiResult<List<IncidentProgress>> =
        apiCall { api.getHistory(id) }.mapResult { changes ->
            changes.map { IncidentProgress(it.id, it.toState.toIncidentState(), it.occurredAt, it.detail) }
        }

    override suspend fun requestVisit(id: String, input: TechnicalVisitInput): ApiResult<Incident> =
        apiCall {
            api.requestVisit(id, RequestVisitDto(input.preferredDate, input.fromTime, input.toTime, input.notes))
        }.mapResult { it.toDomain() }

    private fun IncidentDto.toDomain() = Incident(
        id = id,
        description = description,
        deviceId = deviceId,
        state = state.toIncidentState(),
        registeredAt = registeredAt,
        resolution = resolution,
        waterPointId = waterPointId,
        alertId = alertId,
        technicalVisit = technicalVisit?.let {
            TechnicalVisit(it.preferredDate, it.fromTime, it.toTime, it.technicianName, it.scheduledAt)
        },
    )

    private fun String.toIncidentState() = when (this) {
            "PENDING" -> IncidentState.Pending
            "VISIT_REQUESTED" -> IncidentState.VisitRequested
            "IN_PROGRESS" -> IncidentState.InProgress
            "RESOLVED" -> IncidentState.Resolved
            else -> IncidentState.Unknown
    }
}

private inline fun <T, R> ApiResult<T>.mapResult(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(value))
    ApiResult.Empty -> ApiResult.Empty
    ApiResult.NetworkError -> ApiResult.NetworkError
    ApiResult.Unauthorized -> ApiResult.Unauthorized
    is ApiResult.Failure -> this
}
