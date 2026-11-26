package com.qlic.mobile.feature.tanks.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qlic.mobile.R
import com.qlic.mobile.core.designsystem.FeatureError
import com.qlic.mobile.core.designsystem.QlicTextField
import com.qlic.mobile.feature.devices.domain.Device
import com.qlic.mobile.feature.tanks.data.TankDto
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun TanksScreen(
    viewModel: TanksViewModel,
    modifier: Modifier = Modifier,
    onOpenDevices: (() -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.reload() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.tanks_sprint_title),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f),
                )
                if (viewModel.canWrite && state.locations.isNotEmpty()) {
                    Button(
                        onClick = viewModel::startCreate,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.testTag("tanks-add"),
                    ) {
                        Text(stringResource(R.string.tanks_sprint_add))
                    }
                }
            }
        }
        if (state.locations.isNotEmpty()) {
            item {
                val allLocations = stringResource(R.string.tanks_sprint_all_locations)
                val locationName = state.locations.find { it.id == state.selectedLocationId }?.name
                val selectedName = if (state.selectedLocationId == null) allLocations else {
                    locationName ?: stringResource(R.string.tanks_sprint_location_unavailable)
                }
                TankChoiceField(
                    label = stringResource(R.string.tanks_sprint_location),
                    selectedName = selectedName,
                    choices = listOf(null to allLocations) + state.locations.map { it.id to it.name },
                    onSelect = viewModel::selectLocation,
                    tag = "tanks-location-filter",
                )
            }
        }
        if (state.isLoading) {
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(Modifier.testTag("tanks-loading"))
                }
            }
        }
        state.locationsError?.let {
            item {
                FeatureError(
                    message = stringResource(it.messageRes(R.string.tanks_sprint_location_error)),
                    onRetry = viewModel::reload,
                    tag = "tanks-location-error",
                )
            }
        }
        state.inventoryError?.let {
            item {
                FeatureError(
                    message = stringResource(it.messageRes(R.string.tanks_sprint_inventory_error)),
                    onRetry = viewModel::reload,
                    tag = "tanks-error",
                )
            }
        }
        if (!state.isLoading && state.inventoryError == null) {
            if (state.tanks.isEmpty()) {
                item {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                stringResource(R.string.tanks_sprint_empty),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.testTag("tanks-empty"),
                            )
                            if (viewModel.canWrite && state.locations.isEmpty() && state.locationsError == null) {
                                Text(
                                    stringResource(R.string.tanks_sprint_create_location_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (onOpenDevices != null) {
                                    TextButton(onClick = onOpenDevices) {
                                        Text(stringResource(R.string.tanks_sprint_open_devices))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            items(state.tanks, key = { it.id }) { tank ->
                OutlinedCard(
                    onClick = { viewModel.openTank(tank.id) },
                    modifier = Modifier.fillMaxWidth().testTag("tank-${tank.id}"),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(tank.name, style = MaterialTheme.typography.titleMedium)
                            tank.locationName?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        TankLevel(tank)
                        Text(
                            stringResource(R.string.tanks_sprint_capacity_value, tank.capacityLiters.toDouble()),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    val form = state.form
    if (form != null) {
        TankFormDialog(state, form, viewModel)
    } else {
        state.detail?.let { TankDetailDialog(it, viewModel) }
    }
}

@Composable
private fun TankLevel(tank: TankDto) {
    val percent = tank.currentLevelPercentage
    if (percent == null) {
        Text(
            stringResource(R.string.tanks_sprint_no_level),
            modifier = Modifier.testTag("tank-no-level"),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        val isLow = tank.status == "LOW"
        val colors = MaterialTheme.colorScheme
        Surface(
            shape = CircleShape,
            color = if (isLow) colors.errorContainer else colors.primaryContainer,
            contentColor = if (isLow) colors.onErrorContainer else colors.onPrimaryContainer,
        ) {
            Text(
                stringResource(
                    if (isLow) R.string.tanks_sprint_low_level else R.string.tanks_sprint_level,
                    percent.toDouble(),
                ),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        LinearProgressIndicator(
            progress = { (percent.toFloat() / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = if (isLow) colors.error else colors.primary,
            trackColor = colors.outlineVariant,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

@Composable
private fun TankDetailDialog(state: TankDetailUiState, viewModel: TanksViewModel) {
    val tank = state.tank
    val locale = LocalConfiguration.current.locales[0]
    AlertDialog(
        onDismissRequest = viewModel::closeDetail,
        title = { Text(tank?.name ?: stringResource(R.string.tanks_sprint_detail)) },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.isLoading) {
                    item {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                        }
                    }
                }
                state.error?.let {
                    item {
                        FeatureError(
                            message = stringResource(it.messageRes(R.string.tanks_sprint_detail_error)),
                            onRetry = { viewModel.openTank(state.tankId) },
                            tag = "tank-detail-error",
                        )
                    }
                }
                if (tank != null) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TankLevel(tank)
                            Text(stringResource(R.string.tanks_sprint_critical_value, tank.criticalLevelPercentage.toDouble()))
                            tank.availableLiters?.let {
                                Text(stringResource(R.string.tanks_sprint_available_value, it.toDouble()))
                            }
                            tank.lastReadingAt?.let {
                                Text(stringResource(R.string.tanks_sprint_last_reading, it.tankDateTime(locale)))
                            }
                            tank.prediction?.let { prediction ->
                                val predictedAt = prediction.predictedCriticalAt
                                if (prediction.available && predictedAt != null) {
                                    Text(stringResource(R.string.tanks_sprint_prediction, predictedAt.tankDateTime(locale)))
                                } else {
                                    Text(stringResource(R.string.tanks_sprint_no_prediction))
                                }
                            }
                        }
                    }
                }
                state.levels?.let { levels ->
                    item {
                        Text(stringResource(R.string.tanks_sprint_history), style = MaterialTheme.typography.titleSmall)
                    }
                    if (levels.isEmpty()) {
                        item {
                            Text(
                                stringResource(R.string.tanks_sprint_no_history),
                                Modifier.testTag("tank-history-empty"),
                            )
                        }
                    } else {
                        items(levels.asReversed()) { reading ->
                            Text(
                                stringResource(
                                    R.string.tanks_sprint_history_row,
                                    reading.recordedAt.tankDateTime(locale),
                                    reading.levelPercentage.toDouble(),
                                ),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::closeDetail) { Text(stringResource(R.string.sprint_close)) }
        },
        dismissButton = {
            if (viewModel.canWrite && tank != null && !state.isLoading) {
                TextButton(onClick = { viewModel.startEdit(tank) }, modifier = Modifier.testTag("tank-edit")) {
                    Text(stringResource(R.string.tanks_sprint_edit))
                }
            }
        },
    )
}

@Composable
private fun TankFormDialog(state: TanksUiState, form: TankForm, viewModel: TanksViewModel) {
    val noDevice = stringResource(R.string.tanks_sprint_no_device)
    val selectedDevice = if (form.deviceId == null) noDevice else {
        state.formDevices.find { it.id == form.deviceId }?.displayName()
            ?: stringResource(R.string.tanks_sprint_linked_device)
    }
    AlertDialog(
        onDismissRequest = viewModel::closeForm,
        title = {
            Text(stringResource(if (form.tankId == null) R.string.tanks_sprint_add else R.string.tanks_sprint_edit))
        },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QlicTextField(
                    value = form.name,
                    onValueChange = { viewModel.updateForm(form.copy(name = it)) },
                    label = stringResource(R.string.tanks_sprint_name),
                )
                TankChoiceField(
                    label = stringResource(R.string.tanks_sprint_location),
                    selectedName = state.locations.find { it.id == form.locationId }?.name
                        ?: stringResource(R.string.tanks_sprint_select_location),
                    choices = state.locations.map { it.id to it.name },
                    onSelect = { viewModel.updateForm(form.copy(locationId = it)) },
                    tag = "tank-form-location",
                    enabled = !state.isSaving && state.locations.isNotEmpty(),
                )
                QlicTextField(
                    form.capacity,
                    { viewModel.updateForm(form.copy(capacity = it)) },
                    stringResource(R.string.tanks_sprint_capacity),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                QlicTextField(
                    form.criticalLevel,
                    { viewModel.updateForm(form.copy(criticalLevel = it)) },
                    stringResource(R.string.tanks_sprint_critical),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                TankChoiceField(
                    label = stringResource(R.string.tanks_sprint_device),
                    selectedName = selectedDevice,
                    choices = listOf(null to noDevice) + state.formDevices.map { it.id to it.displayName() },
                    onSelect = { viewModel.updateForm(form.copy(deviceId = it)) },
                    tag = "tank-form-device",
                    enabled = !state.isSaving && !state.isLoadingDevices && state.devicesError == null,
                )
                if (state.isLoadingDevices) Text(stringResource(R.string.tanks_sprint_loading_devices))
                state.devicesError?.let {
                    FeatureError(
                        message = stringResource(it.messageRes(R.string.tanks_sprint_device_error)),
                        onRetry = viewModel::reloadDevices,
                        tag = "tank-device-error",
                    )
                }
                state.formError?.let {
                    Text(
                        stringResource(it.messageRes(R.string.tanks_sprint_save_error)),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("tank-form-error"),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !state.isSaving,
                onClick = viewModel::saveTank,
                modifier = Modifier.testTag("tank-save"),
            ) {
                Text(stringResource(if (state.isSaving) R.string.common_saving else R.string.sprint_save))
            }
        },
        dismissButton = {
            TextButton(enabled = !state.isSaving, onClick = viewModel::closeForm) {
                Text(stringResource(R.string.sprint_cancel))
            }
        },
    )
}

@Composable
private fun TankChoiceField(
    label: String,
    selectedName: String,
    choices: List<Pair<String?, String>>,
    onSelect: (String?) -> Unit,
    tag: String,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        OutlinedButton(
            enabled = enabled,
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth().testTag(tag),
        ) {
            Text(selectedName, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            choices.forEach { (id, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        expanded = false
                        onSelect(id)
                    },
                )
            }
        }
    }
}

private fun Device.displayName(): String = name?.takeIf(String::isNotBlank) ?: serialNumber

private fun String.tankDateTime(locale: Locale): String = runCatching {
    val formatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale)
    LocalDateTime.parse(this).format(formatter)
}.getOrDefault(this)

private fun TanksError.messageRes(fallback: Int): Int = when (this) {
    TanksError.Network -> R.string.sprint_network_error
    TanksError.Unauthorized -> R.string.sprint_session_error
    TanksError.Forbidden -> R.string.sprint_forbidden
    TanksError.NotFound -> R.string.tanks_sprint_not_found
    TanksError.InvalidData -> R.string.tanks_sprint_invalid
    TanksError.Conflict -> R.string.tanks_sprint_conflict
    TanksError.Server -> fallback
}
