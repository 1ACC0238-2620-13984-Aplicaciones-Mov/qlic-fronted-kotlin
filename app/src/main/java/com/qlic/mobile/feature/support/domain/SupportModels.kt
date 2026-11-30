package com.qlic.mobile.feature.support.domain

import com.qlic.mobile.core.network.ApiResult

enum class IncidentState { Pending, VisitRequested, InProgress, Resolved, Unknown }
enum class IncidentTarget { Device, WaterPoint, Alert }

data class Incident(
    val id: String,
    val description: String,
    val deviceId: String?,
    val state: IncidentState,
    val registeredAt: String,
    val resolution: String?,
    val waterPointId: String? = null,
    val alertId: String? = null,
    val technicalVisit: TechnicalVisit? = null,
)

data class RegisterIncidentInput(
    val description: String,
    val deviceId: String? = null,
    val waterPointId: String? = null,
    val alertId: String? = null,
)

data class TechnicalVisitInput(
    val preferredDate: String,
    val fromTime: String,
    val toTime: String,
    val notes: String?,
)

data class TechnicalVisit(
    val preferredDate: String,
    val fromTime: String,
    val toTime: String,
    val technicianName: String?,
    val scheduledAt: String?,
)

data class IncidentProgress(
    val id: String,
    val state: IncidentState,
    val occurredAt: String,
    val detail: String?,
)

interface SupportRepository {
    suspend fun getIncidents(): ApiResult<List<Incident>>
    suspend fun getIncident(id: String): ApiResult<Incident>
    suspend fun getHistory(id: String): ApiResult<List<IncidentProgress>>
    suspend fun registerIncident(input: RegisterIncidentInput): ApiResult<Incident>
    suspend fun requestVisit(id: String, input: TechnicalVisitInput): ApiResult<Incident>
}

const val MAX_INCIDENT_DESCRIPTION = 500
