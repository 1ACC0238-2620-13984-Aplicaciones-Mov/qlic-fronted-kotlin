package com.qlic.mobile.feature.devices.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.qlic.mobile.R
import com.qlic.mobile.core.designsystem.QlicButton
import com.qlic.mobile.core.designsystem.QlicTextField
import com.qlic.mobile.feature.dashboard.data.MonitoringLocation
import com.qlic.mobile.feature.dashboard.data.MonitoringWaterPoint
import com.qlic.mobile.feature.dashboard.presentation.MonitoringDropdown
import com.qlic.mobile.feature.devices.domain.Device
import com.qlic.mobile.feature.devices.domain.DeviceStatus

@Composable
fun DevicesScreen(
    state: DevicesUiState,
    onRetry: () -> Unit,
    onRegisterClick: () -> Unit,
    onAssignClick: (deviceId: String, waterPointId: String) -> Unit,
    modifier: Modifier = Modifier,
    canWrite: Boolean = true,
    onSelectLocation: (String?) -> Unit = {},
    onRenameDevice: (String, String) -> Unit = { _, _ -> },
    onDeleteDevice: (String) -> Unit = {},
    onCreateLocation: (String) -> Unit = {},
    onCreateWaterPoint: (String, String) -> Unit = { _, _ -> },
) {
    var addingLocation by rememberSaveable { mutableStateOf(false) }
    var addingPoint by rememberSaveable { mutableStateOf(false) }
    var editingDeviceId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingDeviceId by rememberSaveable { mutableStateOf<String?>(null) }
    val enabled = !state.isSubmitting
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(stringResource(R.string.devices_title), style = MaterialTheme.typography.headlineMedium)
        }

        if (canWrite) item {
            QlicButton(
                text = stringResource(R.string.devices_add),
                onClick = onRegisterClick,
                enabled = enabled,
                modifier = Modifier.testTag("devices-add"),
            )
        }

        if (state.catalogEnabled) item {
            DeviceCatalog(
                state = state,
                canWrite = canWrite,
                onSelectLocation = onSelectLocation,
                onAddLocation = { addingLocation = true },
                onAddPoint = { addingPoint = true },
                onRetry = onRetry,
            )
        }

        state.operationError?.let { error ->
            item { Text(stringResource(error.labelResource()), color = MaterialTheme.colorScheme.error) }
        }

        when {
            state.isLoading -> item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(Modifier.testTag("devices-loading"))
                }
            }
            state.error != null -> item { DevicesErrorContent(state.error, onRetry) }
            state.devices.isEmpty() -> item { DevicesEmptyContent() }
            else -> items(state.devices, key = Device::id) { device ->
                DeviceCard(
                    device = device,
                    waterPoints = state.waterPoints,
                    canWrite = canWrite,
                    enabled = enabled,
                    onRenameClick = { editingDeviceId = device.id },
                    onAssignClick = onAssignClick,
                    onDeleteClick = { deletingDeviceId = device.id },
                )
            }
        }
    }

    if (canWrite && addingLocation) NameDialog(
        title = stringResource(R.string.monitoring_add_location),
        label = stringResource(R.string.monitoring_location_name),
        enabled = enabled,
        onDismiss = { addingLocation = false },
        onSubmit = onCreateLocation,
    )
    if (canWrite && addingPoint && state.locations.isNotEmpty()) {
        WaterPointDialog(
            locations = state.locations,
            selectedLocationId = state.selectedLocationId,
            enabled = enabled,
            onDismiss = { addingPoint = false },
            onSubmit = onCreateWaterPoint,
        )
    }
    val editing = state.devices.firstOrNull { it.id == editingDeviceId }
    if (canWrite && editing != null) NameDialog(
        title = stringResource(R.string.monitoring_rename_device),
        label = stringResource(R.string.monitoring_device_name),
        initialValue = editing.name.orEmpty(),
        allowBlank = true,
        maxLength = 60,
        enabled = enabled,
        onDismiss = { editingDeviceId = null },
        onSubmit = { onRenameDevice(editing.id, it) },
    )
    val deleting = state.devices.firstOrNull { it.id == deletingDeviceId }
    if (canWrite && deleting != null) {
        AlertDialog(
            onDismissRequest = { if (enabled) deletingDeviceId = null },
            title = { Text(stringResource(R.string.devices_delete_title)) },
            text = { Text(stringResource(R.string.devices_delete_description, deleting.name ?: deleting.serialNumber)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteDevice(deleting.id)
                        deletingDeviceId = null
                    },
                    enabled = enabled,
                ) { Text(stringResource(R.string.devices_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deletingDeviceId = null }, enabled = enabled) {
                    Text(stringResource(R.string.account_cancel))
                }
            },
        )
    }
}

@Composable
private fun DeviceCatalog(
    state: DevicesUiState,
    canWrite: Boolean,
    onSelectLocation: (String?) -> Unit,
    onAddLocation: () -> Unit,
    onAddPoint: () -> Unit,
    onRetry: () -> Unit,
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (state.locations.isNotEmpty()) {
                val allLocations = stringResource(R.string.monitoring_all_locations)
                MonitoringDropdown(
                    label = state.locations.firstOrNull { it.id == state.selectedLocationId }?.name ?: allLocations,
                    choices = listOf(null to allLocations) + state.locations.map { it.id to it.name },
                    enabled = !state.isSubmitting,
                    onSelect = onSelectLocation,
                    modifier = Modifier.testTag("devices-location"),
                )
            }
            when {
                state.isCatalogLoading -> Text(stringResource(R.string.monitoring_catalog_loading))
                state.catalogError != null -> DevicesErrorContent(state.catalogError, onRetry)
                state.locations.isEmpty() -> Text(stringResource(R.string.monitoring_no_locations))
                state.waterPoints.isEmpty() -> Text(stringResource(R.string.monitoring_no_points))
            }
            if (canWrite && !state.isCatalogLoading && state.catalogError == null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onAddLocation, enabled = !state.isSubmitting) {
                        Text(stringResource(R.string.monitoring_add_location))
                    }
                    if (state.locations.isNotEmpty()) {
                        OutlinedButton(onClick = onAddPoint, enabled = !state.isSubmitting) {
                            Text(stringResource(R.string.monitoring_add_point))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DevicesEmptyContent() {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.devices_empty_title), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.devices_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DevicesErrorContent(error: DevicesError, onRetry: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(error.labelResource()), color = MaterialTheme.colorScheme.error)
        QlicButton(stringResource(R.string.devices_retry), onRetry)
    }
}

internal fun DevicesError.labelResource(): Int = when (this) {
    DevicesError.Network -> R.string.devices_error_network
    DevicesError.Unauthorized -> R.string.devices_error_session
    DevicesError.Forbidden -> R.string.monitoring_forbidden
    DevicesError.Conflict -> R.string.monitoring_conflict
    DevicesError.Invalid -> R.string.monitoring_invalid
    DevicesError.Server -> R.string.devices_error_server
}

@Composable
private fun DeviceCard(
    device: Device,
    waterPoints: List<MonitoringWaterPoint>,
    canWrite: Boolean,
    enabled: Boolean,
    onRenameClick: () -> Unit,
    onAssignClick: (String, String) -> Unit,
    onDeleteClick: () -> Unit,
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(device.name ?: device.serialNumber, style = MaterialTheme.typography.titleMedium)
                if (device.name != null) {
                    Text(
                        device.serialNumber,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    device.model,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val point = waterPoints.firstOrNull { it.id == device.waterPointId }
            val pointLabel = when {
                point != null -> point.name
                device.waterPointId != null -> stringResource(R.string.monitoring_point_unavailable)
                else -> stringResource(R.string.monitoring_unassigned)
            }
            Text(
                stringResource(R.string.monitoring_device_point, pointLabel),
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                DeviceStatusBadge(device.status)
                Text(
                    stringResource(R.string.devices_battery, device.batteryPercentage),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (canWrite) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onRenameClick, enabled = enabled) {
                        Text(stringResource(R.string.monitoring_rename_device))
                    }
                    TextButton(onClick = onDeleteClick, enabled = enabled) {
                        Text(stringResource(R.string.devices_delete))
                    }
                    MonitoringDropdown(
                        label = stringResource(R.string.devices_assign),
                        choices = waterPoints.map {
                            val title = it.locationName?.let { location ->
                                stringResource(R.string.monitoring_point_location, it.name, location)
                            } ?: it.name
                            it.id to title
                        },
                        onSelect = { selectedId -> selectedId?.let { onAssignClick(device.id, it) } },
                        enabled = enabled,
                        modifier = Modifier.testTag("devices-point-picker"),
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceStatusBadge(status: DeviceStatus) {
    val (background, foreground) = when (status) {
        DeviceStatus.Online -> Color(0xFFDCFCE7) to Color(0xFF166534)
        DeviceStatus.LowBattery -> Color(0xFFFFF1CD) to Color(0xFF8A5100)
        DeviceStatus.Calibrating -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        DeviceStatus.Offline, DeviceStatus.Unknown -> Color(0xFFF0F2F5) to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = background, contentColor = foreground, shape = CircleShape) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(6.dp).background(foreground, CircleShape))
            Text(stringResource(status.labelResource()), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun NameDialog(
    title: String,
    label: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
    initialValue: String = "",
    allowBlank: Boolean = false,
    maxLength: Int = 80,
    enabled: Boolean = true,
) {
    var name by rememberSaveable(initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { QlicTextField(value = name, onValueChange = { name = it }, label = label) },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(name.trim()); onDismiss() },
                enabled = enabled && (allowBlank || name.isNotBlank()) && name.trim().length <= maxLength,
            ) { Text(stringResource(R.string.device_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.monitoring_cancel)) }
        },
    )
}

@Composable
private fun WaterPointDialog(
    locations: List<MonitoringLocation>,
    selectedLocationId: String?,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var locationId by rememberSaveable { mutableStateOf(selectedLocationId ?: locations.first().id) }
    val selectedLocation = locations.firstOrNull { it.id == locationId }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.monitoring_add_point)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MonitoringDropdown(
                    label = selectedLocation?.name ?: stringResource(R.string.monitoring_select_location),
                    choices = locations.map { it.id to it.name },
                    onSelect = { it?.let { id -> locationId = id } },
                )
                QlicTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.monitoring_point_name),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(locationId, name.trim()); onDismiss() },
                enabled = enabled && selectedLocation != null && name.trim().length in 1..80,
            ) { Text(stringResource(R.string.device_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.monitoring_cancel)) }
        },
    )
}

private fun DeviceStatus.labelResource(): Int = when (this) {
    DeviceStatus.Online -> R.string.devices_status_online
    DeviceStatus.Offline -> R.string.devices_status_offline
    DeviceStatus.LowBattery -> R.string.devices_status_low_battery
    DeviceStatus.Calibrating -> R.string.devices_status_calibrating
    DeviceStatus.Unknown -> R.string.devices_status_unknown
}
