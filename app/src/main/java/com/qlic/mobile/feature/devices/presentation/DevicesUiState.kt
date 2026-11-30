package com.qlic.mobile.feature.devices.presentation

import com.qlic.mobile.feature.devices.domain.Device
import com.qlic.mobile.feature.dashboard.data.MonitoringLocation
import com.qlic.mobile.feature.dashboard.data.MonitoringWaterPoint

data class DevicesUiState(
    val isLoading: Boolean = false,
    val devices: List<Device> = emptyList(),
    val error: DevicesError? = null,
    val isSubmitting: Boolean = false,
    val formError: DeviceFormError? = null,
    val operationSucceeded: Boolean = false,
    val locations: List<MonitoringLocation> = emptyList(),
    val waterPoints: List<MonitoringWaterPoint> = emptyList(),
    val selectedLocationId: String? = null,
    val catalogEnabled: Boolean = false,
    val isCatalogLoading: Boolean = false,
    val catalogError: DevicesError? = null,
    val operationError: DevicesError? = null,
)

enum class DevicesError {
    Network,
    Unauthorized,
    Forbidden,
    Conflict,
    Invalid,
    Server,
}

enum class DeviceFormError {
    QrPayloadRequired,
    SerialNumberRequired,
    ModelRequired,
    InvalidWaterPointId,
}
