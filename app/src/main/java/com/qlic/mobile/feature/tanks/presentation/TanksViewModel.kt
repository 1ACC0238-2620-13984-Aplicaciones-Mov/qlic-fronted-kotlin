package com.qlic.mobile.feature.tanks.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qlic.mobile.core.network.ApiResult
import com.qlic.mobile.core.network.apiCall
import com.qlic.mobile.feature.dashboard.data.MonitoringLocation
import com.qlic.mobile.feature.devices.domain.Device
import com.qlic.mobile.feature.tanks.data.SaveTankDto
import com.qlic.mobile.feature.tanks.data.TankDto
import com.qlic.mobile.feature.tanks.data.TankLevelDto
import com.qlic.mobile.feature.tanks.data.TanksApi
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TanksError { Network, Unauthorized, Forbidden, NotFound, InvalidData, Conflict, Server }

data class TankDetailUiState(
    val tankId: String,
    val tank: TankDto? = null,
    val levels: List<TankLevelDto>? = null,
    val isLoading: Boolean = true,
    val error: TanksError? = null,
)

data class TankForm(
    val tankId: String? = null,
    val locationId: String? = null,
    val name: String = "",
    val capacity: String = "",
    val criticalLevel: String = "20",
    val deviceId: String? = null,
)

data class TanksUiState(
    val tanks: List<TankDto> = emptyList(),
    val locations: List<MonitoringLocation> = emptyList(),
    val selectedLocationId: String? = null,
    val isLoading: Boolean = false,
    val inventoryError: TanksError? = null,
    val locationsError: TanksError? = null,
    val detail: TankDetailUiState? = null,
    val form: TankForm? = null,
    val formDevices: List<Device> = emptyList(),
    val isLoadingDevices: Boolean = false,
    val devicesError: TanksError? = null,
    val isSaving: Boolean = false,
    val formError: TanksError? = null,
)

class TanksViewModel(
    private val api: TanksApi,
    val canWrite: Boolean,
    private val locations: suspend () -> ApiResult<List<MonitoringLocation>>,
    private val devices: suspend () -> ApiResult<List<Device>>,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    private val today: () -> LocalDate = LocalDate::now,
) : ViewModel() {
    private val _state = MutableStateFlow(TanksUiState(isLoading = true))
    val state = _state.asStateFlow()
    private var inventoryJob: Job? = null
    private var detailJob: Job? = null
    private var devicesJob: Job? = null

    fun selectLocation(locationId: String?) {
        if (_state.value.selectedLocationId == locationId) return
        _state.update { it.copy(selectedLocationId = locationId, tanks = emptyList()) }
        reload()
    }

    fun reload() {
        inventoryJob?.cancel()
        val locationId = _state.value.selectedLocationId
        _state.update { it.copy(isLoading = true, inventoryError = null, locationsError = null) }
        inventoryJob = viewModelScope.launch(dispatcher) {
            val tanksRequest = async { apiCall { api.getTanks(locationId) } }
            val locationsRequest = async { locations() }
            val inventory = tanksRequest.await()
            val availableLocations = locationsRequest.await()
            _state.update {
                it.copy(
                    tanks = (inventory as? ApiResult.Success)?.value.orEmpty(),
                    locations = (availableLocations as? ApiResult.Success)?.value ?: it.locations,
                    isLoading = false,
                    inventoryError = inventory.asTanksError(),
                    locationsError = availableLocations.asTanksError(),
                )
            }
        }
    }

    fun openTank(tankId: String) {
        detailJob?.cancel()
        val today = today()
        val start = today.minusDays(29).toString()
        val end = today.toString()
        _state.update { it.copy(detail = TankDetailUiState(tankId, it.tanks.find { tank -> tank.id == tankId })) }
        detailJob = viewModelScope.launch(dispatcher) {
            val tankRequest = async { apiCall { api.getTank(tankId) } }
            val levelsRequest = async { apiCall { api.getLevels(tankId, start, end) } }
            val tank = tankRequest.await()
            val levels = levelsRequest.await()
            _state.update {
                it.copy(
                    detail = TankDetailUiState(
                        tankId = tankId,
                        tank = (tank as? ApiResult.Success)?.value,
                        levels = (levels as? ApiResult.Success)?.value,
                        isLoading = false,
                        error = tank.asTanksError() ?: levels.asTanksError(),
                    ),
                )
            }
        }
    }

    fun closeDetail() {
        detailJob?.cancel()
        _state.update { it.copy(detail = null) }
    }

    fun startCreate() {
        val current = _state.value
        if (!canWrite || current.locations.isEmpty() || current.form != null) return
        val locationId = current.selectedLocationId
            ?.takeIf { id -> current.locations.any { it.id == id } }
            ?: current.locations.singleOrNull()?.id
        showForm(TankForm(locationId = locationId))
    }

    fun startEdit(tank: TankDto) {
        if (!canWrite || _state.value.form != null) return
        showForm(
            TankForm(
                tankId = tank.id,
                locationId = tank.locationId,
                name = tank.name,
                capacity = tank.capacityLiters.stripTrailingZeros().toPlainString(),
                criticalLevel = tank.criticalLevelPercentage.stripTrailingZeros().toPlainString(),
                deviceId = tank.deviceId,
            ),
        )
    }

    fun updateForm(form: TankForm) {
        if (!canWrite || _state.value.form == null || _state.value.isSaving) return
        _state.update { it.copy(form = form, formError = null) }
    }

    fun closeForm() {
        if (_state.value.isSaving) return
        devicesJob?.cancel()
        _state.update { it.copy(form = null, formError = null, devicesError = null, isLoadingDevices = false) }
    }

    fun reloadDevices() {
        if (!canWrite || _state.value.form == null) return
        devicesJob?.cancel()
        _state.update { it.copy(isLoadingDevices = true, devicesError = null) }
        devicesJob = viewModelScope.launch(dispatcher) {
            val result = devices()
            _state.update {
                it.copy(
                    formDevices = (result as? ApiResult.Success)?.value.orEmpty(),
                    isLoadingDevices = false,
                    devicesError = result.asTanksError(),
                )
            }
        }
    }

    fun saveTank() {
        val current = _state.value
        val form = current.form ?: return
        if (!canWrite || current.isSaving) return
        val request = form.toRequest()
        if (request == null) {
            _state.update { it.copy(formError = TanksError.InvalidData) }
            return
        }
        _state.update { it.copy(isSaving = true, formError = null) }
        viewModelScope.launch(dispatcher) {
            val result = apiCall {
                val tankId = form.tankId
                if (tankId == null) api.createTank(request) else api.updateTank(tankId, request)
            }
            _state.update { it.copy(isSaving = false, formError = result.asTanksError()) }
            if (result is ApiResult.Success) {
                closeForm()
                val savedTank = result.value
                val selectedLocation = _state.value.selectedLocationId
                if (selectedLocation != null && selectedLocation != savedTank.locationId) {
                    selectLocation(savedTank.locationId)
                } else {
                    reload()
                }
                if (_state.value.detail?.tankId == savedTank.id) openTank(savedTank.id)
            }
        }
    }

    private fun showForm(form: TankForm) {
        _state.update { it.copy(form = form, formDevices = emptyList(), formError = null) }
        reloadDevices()
    }
}

private fun TankForm.toRequest(): SaveTankDto? {
    val location = locationId ?: return null
    val trimmedName = name.trim()
    val capacityLiters = capacity.toTankDecimal() ?: return null
    val threshold = criticalLevel.toTankDecimal() ?: return null
    if (trimmedName.isEmpty() || trimmedName.length > 80 || capacityLiters < BigDecimal.ONE) return null
    if (threshold < BigDecimal.ONE || threshold > BigDecimal("99")) return null
    return SaveTankDto(location, trimmedName, capacityLiters, threshold, deviceId)
}

private val tankDecimalPattern = Regex("""[0-9]{1,10}([,.][0-9]{1,2})?""")

private fun String.toTankDecimal(): BigDecimal? =
    trim().takeIf(tankDecimalPattern::matches)?.replace(',', '.')?.toBigDecimalOrNull()

private fun ApiResult<*>.asTanksError(): TanksError? = when (this) {
    is ApiResult.Success -> null
    ApiResult.NetworkError -> TanksError.Network
    ApiResult.Unauthorized -> TanksError.Unauthorized
    is ApiResult.Failure -> when (statusCode) {
        400, 422 -> TanksError.InvalidData
        403 -> TanksError.Forbidden
        404 -> TanksError.NotFound
        409 -> TanksError.Conflict
        else -> TanksError.Server
    }
    ApiResult.Empty -> TanksError.Server
}
