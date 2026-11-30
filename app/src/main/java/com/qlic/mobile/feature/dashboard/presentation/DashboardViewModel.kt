package com.qlic.mobile.feature.dashboard.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qlic.mobile.core.network.ApiResult
import com.qlic.mobile.feature.alerts.domain.AlertRepository
import com.qlic.mobile.feature.alerts.domain.AlertState
import com.qlic.mobile.feature.alerts.domain.Urgency
import com.qlic.mobile.feature.dashboard.data.ConsumptionHistory
import com.qlic.mobile.feature.dashboard.data.MonitoringRepository
import com.qlic.mobile.feature.devices.domain.DeviceRepository
import com.qlic.mobile.feature.devices.domain.DeviceStatus
import com.qlic.mobile.feature.subscriptions.domain.SubscriptionRepository
import java.time.LocalDate
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DashboardViewModel(
    private val deviceRepository: DeviceRepository,
    private val alertRepository: AlertRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val monitoringRepository: MonitoringRepository? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(
        DashboardUiState(
            telemetry = if (monitoringRepository == null) null else DashboardSection(),
            history = if (monitoringRepository == null) null else DashboardSection(),
        ),
    )
    val state: StateFlow<DashboardUiState> = _state.asStateFlow()
    private var dashboardJob: Job? = null
    private var historyJob: Job? = null
    private var locationsJob: Job? = null
    private var dashboardOpened = false

    init {
        if (monitoringRepository == null) retryDevices() else retryTelemetry()
        retryAlerts()
        retrySubscription()
    }

    fun refreshOnReturn() {
        if (dashboardOpened) {
            retryDevices()
            retryAlerts()
            retrySubscription()
        }
        dashboardOpened = true
    }

    fun retryDevices() {
        if (monitoringRepository != null) {
            retryTelemetry()
            return
        }
        _state.update { it.copy(devices = it.devices.copy(isLoading = true, error = null)) }
        viewModelScope.launch(dispatcher) {
            when (val result = deviceRepository.getDevices()) {
                is ApiResult.Success -> {
                    val devices = result.value
                    _state.update {
                        it.copy(
                            devices = DashboardSection(
                                isLoading = false,
                                data = DeviceMetrics(
                                    total = devices.size,
                                    online = devices.count { device -> device.status == DeviceStatus.Online },
                                    attentionRequired = devices.count { device ->
                                        when (device.status) {
                                            DeviceStatus.Offline,
                                            DeviceStatus.LowBattery,
                                            DeviceStatus.Unknown -> true
                                            DeviceStatus.Online,
                                            DeviceStatus.Calibrating -> false
                                        }
                                    },
                                ),
                            ),
                        )
                    }
                }
                ApiResult.Empty -> _state.update {
                    it.copy(devices = DashboardSection(false, DeviceMetrics(0, 0, 0)))
                }
                else -> _state.update {
                    it.copy(devices = DashboardSection(false, error = result.toDashboardError()))
                }
            }
        }
    }

    fun selectLocation(id: String?) {
        if (_state.value.selectedLocationId == id) return
        loadDashboard(id)
    }

    fun retryTelemetry() {
        val monitoring = monitoringRepository ?: return
        locationsJob?.cancel()
        _state.update { it.copy(locationError = null) }
        locationsJob = viewModelScope.launch(dispatcher) {
            when (val result = monitoring.getLocations()) {
                is ApiResult.Success -> _state.update { it.copy(locations = result.value) }
                ApiResult.Empty -> _state.update { it.copy(locations = emptyList()) }
                else -> _state.update { it.copy(locationError = result.toDashboardError()) }
            }
        }
        loadDashboard(_state.value.selectedLocationId)
    }

    private fun loadDashboard(locationId: String?) {
        val monitoring = monitoringRepository ?: return
        dashboardJob?.cancel()
        historyJob?.cancel()
        _state.update {
            it.copy(
                selectedLocationId = locationId,
                telemetry = DashboardSection(),
                devices = DashboardSection(),
                history = DashboardSection(),
            )
        }
        dashboardJob = viewModelScope.launch(dispatcher) {
            when (val result = monitoring.getDashboard(locationId)) {
                is ApiResult.Success -> {
                    val counts = result.value.dashboard.devices
                    _state.update {
                        it.copy(
                            telemetry = DashboardSection(false, result.value),
                            devices = DashboardSection(
                                false,
                                DeviceMetrics(counts.total, counts.online, counts.lowBattery + counts.offline),
                            ),
                        )
                    }
                }
                else -> _state.update {
                    val error = result.toDashboardError()
                    it.copy(
                        telemetry = DashboardSection(false, error = error),
                        devices = DashboardSection(false, error = error),
                    )
                }
            }
        }
        historyJob = viewModelScope.launch(dispatcher) {
            val today = LocalDate.now()
            val result = monitoring.getConsumptionHistory(today.minusDays(6), today, locationId)
            val history: DashboardSection<ConsumptionHistory> = when (result) {
                is ApiResult.Success -> DashboardSection(false, result.value)
                else -> DashboardSection(false, error = result.toDashboardError())
            }
            ensureActive()
            _state.update { if (it.selectedLocationId == locationId) it.copy(history = history) else it }
        }
    }

    fun retryAlerts() {
        _state.update { it.copy(alerts = it.alerts.copy(isLoading = true, error = null)) }
        viewModelScope.launch(dispatcher) {
            when (val result = alertRepository.getAlerts()) {
                is ApiResult.Success -> {
                    val alerts = result.value
                    _state.update {
                        it.copy(
                            alerts = DashboardSection(
                                isLoading = false,
                                data = AlertMetrics(
                                    open = alerts.count { alert -> alert.state == AlertState.Active },
                                    critical = alerts.count { alert -> alert.urgency == Urgency.Critical },
                                    acknowledged = alerts.count { alert -> alert.state == AlertState.Acknowledged },
                                ),
                            ),
                        )
                    }
                }
                ApiResult.Empty -> _state.update {
                    it.copy(alerts = DashboardSection(false, AlertMetrics(0, 0, 0)))
                }
                else -> _state.update {
                    it.copy(alerts = DashboardSection(false, error = result.toDashboardError()))
                }
            }
        }
    }

    fun retrySubscription() {
        _state.update { it.copy(subscription = it.subscription.copy(isLoading = true, error = null)) }
        viewModelScope.launch(dispatcher) {
            when (val result = subscriptionRepository.getCurrentSubscription()) {
                is ApiResult.Success -> {
                    val subscription = result.value
                    _state.update {
                        it.copy(
                            subscription = DashboardSection(
                                isLoading = false,
                                data = SubscriptionMetrics(
                                    currentPlan = subscription?.currentPlan,
                                    status = subscription?.status,
                                    paidFeaturesEnabled = subscription?.paidFeaturesEnabled ?: false,
                                    maxWaterPointsAllowed = subscription?.maxWaterPointsAllowed ?: 0,
                                ),
                            ),
                        )
                    }
                }
                ApiResult.Empty -> _state.update {
                    it.copy(subscription = DashboardSection(false, SubscriptionMetrics(null, null, false, 0)))
                }
                else -> _state.update {
                    it.copy(subscription = DashboardSection(false, error = result.toDashboardError()))
                }
            }
        }
    }

    private fun ApiResult<*>.toDashboardError(): DashboardError = when (this) {
        ApiResult.NetworkError -> DashboardError.Network
        ApiResult.Unauthorized -> DashboardError.Unauthorized
        is ApiResult.Failure -> if (statusCode == 403) DashboardError.Forbidden else DashboardError.Server
        else -> DashboardError.Server
    }
}
