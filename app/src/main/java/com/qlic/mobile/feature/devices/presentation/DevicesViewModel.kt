package com.qlic.mobile.feature.devices.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qlic.mobile.core.network.ApiResult
import com.qlic.mobile.feature.dashboard.data.MonitoringRepository
import com.qlic.mobile.feature.devices.domain.Device
import com.qlic.mobile.feature.devices.domain.DeviceRepository
import com.qlic.mobile.feature.devices.domain.RegisterDeviceInput
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DevicesViewModel(
    private val repository: DeviceRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val monitoringRepository: MonitoringRepository? = null,
    private val canWrite: Boolean = true,
) : ViewModel() {
    private val _state = MutableStateFlow(
        DevicesUiState(isLoading = true, catalogEnabled = monitoringRepository != null),
    )
    val state: StateFlow<DevicesUiState> = _state.asStateFlow()
    private var devicesJob: Job? = null
    private var catalogJob: Job? = null

    init {
        retry()
    }

    fun retry() {
        if (_state.value.isSubmitting) return
        loadCatalog()
        loadDevices()
    }

    fun selectLocation(locationId: String?) {
        if (_state.value.isSubmitting || _state.value.selectedLocationId == locationId) return
        _state.update { it.copy(selectedLocationId = locationId, devices = emptyList()) }
        loadDevices()
    }

    fun registerDevice(qrPayload: String, serialNumber: String, model: String) {
        if (_state.value.isSubmitting) return
        val error = when {
            qrPayload.isBlank() -> DeviceFormError.QrPayloadRequired
            serialNumber.isBlank() -> DeviceFormError.SerialNumberRequired
            model.isBlank() -> DeviceFormError.ModelRequired
            else -> null
        }
        if (error != null) {
            _state.update { it.copy(formError = error, operationSucceeded = false) }
            return
        }
        write(
            operation = { repository.registerDevice(RegisterDeviceInput(qrPayload, serialNumber, model)) },
            onSuccess = { current, device ->
                current.withDevice(device).copy(operationSucceeded = true)
            },
        )
    }

    fun assignWaterPoint(deviceId: String, waterPointId: String) {
        if (_state.value.isSubmitting) return
        if (runCatching { UUID.fromString(waterPointId) }.isFailure) {
            _state.update { it.copy(formError = DeviceFormError.InvalidWaterPointId) }
            return
        }
        write(
            operation = { repository.assignWaterPoint(deviceId, waterPointId) },
            onSuccess = { state, device -> state.withDevice(device) },
        )
    }

    fun renameDevice(deviceId: String, name: String) {
        val device = _state.value.devices.firstOrNull { it.id == deviceId } ?: return
        if (name.trim().length > 60) {
            showInvalidInput()
            return
        }
        write(
            operation = {
                repository.renameDevice(device.id, name.trim().ifEmpty { null }, device.waterPointId)
            },
            onSuccess = { state, updated -> state.withDevice(updated) },
        )
    }

    fun deleteDevice(deviceId: String) {
        if (_state.value.devices.none { it.id == deviceId }) return
        write(
            operation = { repository.deleteDevice(deviceId) },
            onSuccess = { state, _ -> state.copy(devices = state.devices.filterNot { it.id == deviceId }) },
        )
    }

    fun createLocation(name: String) {
        val monitoring = monitoringRepository ?: return
        val trimmed = name.trim()
        if (trimmed.length !in 1..80) {
            showInvalidInput()
            return
        }
        write(
            operation = { monitoring.createLocation(trimmed) },
            onSuccess = { state, location ->
                state.copy(locations = state.locations.filterNot { it.id == location.id } + location)
            },
        )
    }

    fun createWaterPoint(locationId: String, name: String) {
        val monitoring = monitoringRepository ?: return
        val trimmed = name.trim()
        if (locationId.isBlank() || trimmed.length !in 1..80) {
            showInvalidInput()
            return
        }
        write(
            operation = { monitoring.createWaterPoint(locationId, trimmed) },
            onSuccess = { state, point ->
                state.copy(waterPoints = state.waterPoints.filterNot { it.id == point.id } + point)
            },
        )
    }

    private fun <T> write(
        operation: suspend () -> ApiResult<T>,
        onSuccess: (DevicesUiState, T) -> DevicesUiState,
    ) {
        if (_state.value.isSubmitting) return
        if (!canWrite) {
            _state.update { it.copy(operationError = DevicesError.Forbidden) }
            return
        }
        val reloadDevices = _state.value.isLoading
        devicesJob?.cancel()
        _state.update {
            it.copy(
                isLoading = false,
                isSubmitting = true,
                formError = null,
                operationSucceeded = false,
                operationError = null,
            )
        }
        viewModelScope.launch(dispatcher) {
            when (val result = operation()) {
                is ApiResult.Success -> _state.update { current ->
                    onSuccess(current, result.value).copy(isSubmitting = false)
                }
                else -> _state.update {
                    it.copy(isSubmitting = false, operationError = result.toDevicesError())
                }
            }
            if (reloadDevices) loadDevices()
        }
    }

    private fun loadDevices() {
        devicesJob?.cancel()
        val locationId = _state.value.selectedLocationId
        _state.update { it.copy(isLoading = true, error = null) }
        devicesJob = viewModelScope.launch(dispatcher) {
            when (val result = repository.getDevices(locationId)) {
                is ApiResult.Success -> _state.update {
                    it.copy(isLoading = false, devices = result.value, error = null)
                }
                ApiResult.Empty -> _state.update { it.copy(isLoading = false, devices = emptyList()) }
                else -> _state.update {
                    it.copy(isLoading = false, error = result.toDevicesError())
                }
            }
        }
    }

    private fun loadCatalog() {
        val monitoring = monitoringRepository ?: return
        catalogJob?.cancel()
        _state.update { it.copy(isCatalogLoading = true, catalogError = null) }
        catalogJob = viewModelScope.launch(dispatcher) {
            val locations = monitoring.getLocations()
            val points = monitoring.getWaterPoints()
            val error = listOf(locations, points)
                .firstOrNull { it !is ApiResult.Success && it != ApiResult.Empty }
            _state.update { current ->
                current.copy(
                    isCatalogLoading = false,
                    locations = (locations as? ApiResult.Success)?.value ?: current.locations,
                    waterPoints = (points as? ApiResult.Success)?.value ?: current.waterPoints,
                    catalogError = error?.toDevicesError(),
                )
            }
        }
    }

    private fun showInvalidInput() {
        _state.update { it.copy(operationError = DevicesError.Invalid) }
    }

    private fun ApiResult<*>.toDevicesError(): DevicesError = when (this) {
        ApiResult.NetworkError -> DevicesError.Network
        ApiResult.Unauthorized -> DevicesError.Unauthorized
        is ApiResult.Failure -> when (statusCode) {
            400, 422 -> DevicesError.Invalid
            403 -> DevicesError.Forbidden
            409 -> DevicesError.Conflict
            else -> DevicesError.Server
        }
        else -> DevicesError.Server
    }

    private fun DevicesUiState.withDevice(device: Device): DevicesUiState {
        val previous = devices.firstOrNull { it.id == device.id }
        val matchingLocation = selectedLocationId == null ||
            (previous != null && previous.waterPointId == device.waterPointId) ||
            waterPoints.any { it.id == device.waterPointId && it.locationId == selectedLocationId }
        val remaining = devices.filterNot { it.id == device.id }
        val updated = if (matchingLocation) remaining + device else remaining
        return copy(devices = updated)
    }
}
