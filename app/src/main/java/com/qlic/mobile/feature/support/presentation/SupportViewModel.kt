package com.qlic.mobile.feature.support.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qlic.mobile.core.network.ApiResult
import com.qlic.mobile.feature.dashboard.data.MonitoringWaterPoint
import com.qlic.mobile.feature.devices.domain.Device
import com.qlic.mobile.feature.support.domain.Incident
import com.qlic.mobile.feature.support.domain.IncidentProgress
import com.qlic.mobile.feature.support.domain.IncidentState
import com.qlic.mobile.feature.support.domain.IncidentTarget
import com.qlic.mobile.feature.support.domain.MAX_INCIDENT_DESCRIPTION
import com.qlic.mobile.feature.support.domain.RegisterIncidentInput
import com.qlic.mobile.feature.support.domain.SupportRepository
import com.qlic.mobile.feature.support.domain.TechnicalVisitInput
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SupportError { Network, Unauthorized, Forbidden, VisitForbidden, Conflict, Server }

enum class SupportFormError { EmptyDescription, TooLong, NoTarget }

data class IncidentDetailUiState(
    val id: String,
    val incident: Incident? = null,
    val history: List<IncidentProgress> = emptyList(),
    val isLoading: Boolean = true,
    val error: SupportError? = null,
)

data class SupportUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val incidents: List<Incident> = emptyList(),
    val description: String = "",
    val targetType: IncidentTarget = IncidentTarget.Device,
    val targetId: String? = null,
    val formError: SupportFormError? = null,
    val registered: Boolean = false,
    val error: SupportError? = null,
    val detail: IncidentDetailUiState? = null,
    val isRequestingVisit: Boolean = false,
    val invalidVisit: Boolean = false,
    val devices: List<Device> = emptyList(),
    val waterPoints: List<MonitoringWaterPoint> = emptyList(),
    val isLoadingTargets: Boolean = false,
    val targetsError: SupportError? = null,
)

class SupportViewModel(
    private val repository: SupportRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val canWrite: Boolean = true,
    private val getDevices: suspend () -> ApiResult<List<Device>> = { ApiResult.Success(emptyList()) },
    private val getWaterPoints: suspend () -> ApiResult<List<MonitoringWaterPoint>> = { ApiResult.Success(emptyList()) },
) : ViewModel() {
    private val _state = MutableStateFlow(SupportUiState(isLoading = true))
    val state: StateFlow<SupportUiState> = _state.asStateFlow()
    private var listJob: Job? = null
    private var detailJob: Job? = null

    init {
        load()
    }

    fun retry() = load()

    fun loadTargets() {
        if (!canWrite || _state.value.isLoadingTargets) return
        _state.update { it.copy(isLoadingTargets = true, targetsError = null) }
        viewModelScope.launch(dispatcher) {
            val devices = getDevices()
            val points = getWaterPoints()
            _state.update { state ->
                state.copy(
                    devices = (devices as? ApiResult.Success)?.value ?: state.devices,
                    waterPoints = (points as? ApiResult.Success)?.value ?: state.waterPoints,
                    isLoadingTargets = false,
                    targetsError = when {
                        devices !is ApiResult.Success -> devices.toError()
                        points !is ApiResult.Success -> points.toError()
                        else -> null
                    },
                )
            }
        }
    }

    fun onDescriptionChanged(value: String) =
        _state.update { it.copy(description = value, formError = null, registered = false) }

    fun onDeviceSelected(deviceId: String) = onTargetSelected(IncidentTarget.Device, deviceId)

    fun onTargetSelected(type: IncidentTarget, id: String?) =
        _state.update { it.copy(targetType = type, targetId = id, formError = null, registered = false) }

    fun submit() {
        val current = _state.value
        if (!canWrite || current.isSubmitting || current.isLoading || current.isLoadingTargets) return
        val description = current.description.trim()
        val target = current.targetId
        val formError = when {
            description.isEmpty() -> SupportFormError.EmptyDescription
            description.length > MAX_INCIDENT_DESCRIPTION -> SupportFormError.TooLong
            target == null -> SupportFormError.NoTarget
            else -> null
        }
        if (formError != null || target == null) {
            _state.update { it.copy(formError = formError) }
            return
        }
        val input = when (current.targetType) {
            IncidentTarget.Device -> RegisterIncidentInput(description, deviceId = target)
            IncidentTarget.WaterPoint -> RegisterIncidentInput(description, waterPointId = target)
            IncidentTarget.Alert -> RegisterIncidentInput(description, alertId = target)
        }
        _state.update { it.copy(isSubmitting = true, error = null, registered = false) }
        viewModelScope.launch(dispatcher) {
            when (val result = repository.registerIncident(input)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        isSubmitting = false,
                        registered = true,
                        description = "",
                        targetId = null,
                        incidents = listOf(result.value) + it.incidents.filterNot { i -> i.id == result.value.id },
                    )
                }
                else -> _state.update { it.copy(isSubmitting = false, error = result.toError()) }
            }
        }
    }

    fun openIncident(id: String) {
        if (_state.value.isRequestingVisit) return
        detailJob?.cancel()
        val previous = _state.value.detail?.takeIf { it.id == id }
        _state.update {
            it.copy(
                detail = previous?.copy(isLoading = true, error = null) ?: IncidentDetailUiState(id),
                invalidVisit = false,
            )
        }
        detailJob = viewModelScope.launch(dispatcher) {
            when (val result = repository.getIncident(id)) {
                is ApiResult.Success -> updateDetail(result.value)
                else -> _state.update { current ->
                    current.copy(detail = current.detail?.copy(isLoading = false, error = result.toError()))
                }
            }
        }
    }

    fun closeIncident() {
        if (_state.value.isRequestingVisit) return
        detailJob?.cancel()
        _state.update { it.copy(detail = null, invalidVisit = false) }
    }

    fun requestVisit(date: String, from: String, to: String, notes: String) {
        val current = _state.value
        val detail = current.detail ?: return
        if (!canWrite || detail.isLoading || current.isRequestingVisit || detail.incident?.state != IncidentState.Pending) return

        val day = runCatching { LocalDate.parse(date.trim()) }.getOrNull()
        val start = runCatching { LocalTime.parse(from.trim()) }.getOrNull()
        val end = runCatching { LocalTime.parse(to.trim()) }.getOrNull()
        if (day == null || day.isBefore(LocalDate.now()) || start == null || end == null ||
            !end.isAfter(start) || notes.trim().length > 300
        ) {
            _state.update { it.copy(invalidVisit = true) }
            return
        }

        val input = TechnicalVisitInput(day.toString(), start.toString(), end.toString(), notes.trim().ifEmpty { null })
        _state.update { it.copy(isRequestingVisit = true, invalidVisit = false, detail = detail.copy(error = null)) }
        viewModelScope.launch(dispatcher) {
            when (val result = repository.requestVisit(detail.id, input)) {
                is ApiResult.Success -> {
                    _state.update { state ->
                        state.copy(incidents = state.incidents.map { if (it.id == detail.id) result.value else it })
                    }
                    updateDetail(result.value)
                }
                else -> _state.update {
                    val error = result.toError().let { error ->
                        if (error == SupportError.Forbidden) SupportError.VisitForbidden else error
                    }
                    it.copy(detail = it.detail?.copy(error = error))
                }
            }
            _state.update { it.copy(isRequestingVisit = false) }
        }
    }

    private suspend fun updateDetail(incident: Incident) {
        val history = repository.getHistory(incident.id)
        _state.update {
            it.copy(detail = IncidentDetailUiState(
                id = incident.id,
                incident = incident,
                history = (history as? ApiResult.Success)?.value ?: emptyList(),
                isLoading = false,
                error = if (history is ApiResult.Success || history is ApiResult.Empty) null else history.toError(),
            ))
        }
    }

    private fun load() {
        if (_state.value.isSubmitting) return
        listJob?.cancel()
        _state.update { it.copy(isLoading = true, error = null) }
        listJob = viewModelScope.launch(dispatcher) {
            val result = repository.getIncidents()
            _state.update {
                it.copy(
                    isLoading = false,
                    incidents = (result as? ApiResult.Success)?.value ?: it.incidents,
                    error = if (result is ApiResult.Success || result is ApiResult.Empty) null else result.toError(),
                )
            }
        }
    }

    private fun ApiResult<*>.toError(): SupportError = when (this) {
        ApiResult.NetworkError -> SupportError.Network
        ApiResult.Unauthorized -> SupportError.Unauthorized
        is ApiResult.Failure -> when (statusCode) {
            403 -> SupportError.Forbidden
            409 -> SupportError.Conflict
            else -> SupportError.Server
        }
        else -> SupportError.Server
    }
}
