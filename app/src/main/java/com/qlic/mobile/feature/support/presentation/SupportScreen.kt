package com.qlic.mobile.feature.support.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.qlic.mobile.R
import com.qlic.mobile.core.designsystem.FeatureError
import com.qlic.mobile.core.designsystem.QlicButton
import com.qlic.mobile.core.designsystem.QlicTextField
import com.qlic.mobile.feature.devices.domain.Device
import com.qlic.mobile.feature.dashboard.data.MonitoringWaterPoint
import com.qlic.mobile.feature.alerts.domain.AlertState
import com.qlic.mobile.feature.alerts.domain.LeakAlert
import com.qlic.mobile.feature.alerts.presentation.labelResource
import com.qlic.mobile.feature.support.domain.Incident
import com.qlic.mobile.feature.support.domain.IncidentState
import com.qlic.mobile.feature.support.domain.IncidentTarget

@Composable
fun SupportScreen(
    state: SupportUiState,
    devices: List<Device>,
    onRetry: () -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onTargetSelected: (IncidentTarget, String?) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    canWrite: Boolean = true,
    waterPoints: List<MonitoringWaterPoint> = emptyList(),
    alerts: List<LeakAlert> = emptyList(),
    onOpenIncident: (String) -> Unit = {},
    onCloseIncident: () -> Unit = {},
    onRequestVisit: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    visitCovered: Boolean? = null,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.support_eyebrow), color = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.support_title), style = MaterialTheme.typography.headlineMedium)

        if (canWrite) IncidentForm(
            state, devices, waterPoints, alerts, onDescriptionChanged, onTargetSelected, onSubmit,
        )

        (state.error ?: state.targetsError)?.let { error ->
            FeatureError(
                message = stringResource(error.messageResource()),
                onRetry = onRetry,
                tag = "support-error",
            )
        }

        Text(stringResource(R.string.support_history_heading), style = MaterialTheme.typography.titleMedium)
        when {
            state.isLoading -> CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .testTag("support-loading"),
            )
            state.incidents.isEmpty() -> Text(
                stringResource(R.string.support_history_empty),
                modifier = Modifier.testTag("support-empty"),
            )
            else -> state.incidents.forEach { incident -> IncidentCard(incident) { onOpenIncident(incident.id) } }
        }
    }
    state.detail?.let {
        IncidentDialog(
            detail = it,
            canRequestVisit = canWrite && visitCovered != false,
            isRequesting = state.isRequestingVisit,
            invalidVisit = state.invalidVisit,
            onRetry = { onOpenIncident(it.id) },
            onClose = onCloseIncident,
            onRequestVisit = onRequestVisit,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IncidentForm(
    state: SupportUiState,
    devices: List<Device>,
    waterPoints: List<MonitoringWaterPoint>,
    alerts: List<LeakAlert>,
    onDescriptionChanged: (String) -> Unit,
    onTargetSelected: (IncidentTarget, String?) -> Unit,
    onSubmit: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().testTag("support-form")) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.support_form_heading), style = MaterialTheme.typography.titleMedium)
            QlicTextField(
                value = state.description,
                onValueChange = onDescriptionChanged,
                label = stringResource(R.string.support_description),
                modifier = Modifier.testTag("support-description"),
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IncidentTarget.entries.forEach { type ->
                    FilterChip(
                        selected = state.targetType == type,
                        onClick = { if (state.targetType != type) onTargetSelected(type, null) },
                        label = { Text(stringResource(type.labelResource())) },
                        enabled = !state.isSubmitting,
                    )
                }
            }
            val options = when (state.targetType) {
                IncidentTarget.Device -> devices.map { it.id to (it.name ?: "${it.model} · ${it.serialNumber}") }
                IncidentTarget.WaterPoint -> waterPoints.map { it.id to it.name }
                IncidentTarget.Alert -> alerts.filter { it.state == AlertState.Active }.map { alert ->
                    val name = waterPoints.firstOrNull { it.id == alert.waterPointId }?.name
                    val urgency = stringResource(alert.urgency.labelResource())
                    alert.id to listOfNotNull(urgency, name, alert.detectedAt?.toLocalDate()?.toString())
                        .joinToString(" · ")
                }
            }
            if (state.isLoadingTargets) {
                CircularProgressIndicator()
            } else if (options.isEmpty()) {
                Text(stringResource(R.string.sprint_support_targets_empty))
            }
            options.forEach { (id, label) ->
                FilterChip(
                    selected = state.targetId == id,
                    onClick = { onTargetSelected(state.targetType, id) },
                    label = { Text(label) },
                    enabled = !state.isSubmitting,
                    modifier = Modifier.testTag("support-target-$id"),
                )
            }
            state.formError?.let { error ->
                Text(
                    stringResource(
                        when (error) {
                            SupportFormError.EmptyDescription -> R.string.support_error_empty
                            SupportFormError.TooLong -> R.string.support_error_too_long
                            SupportFormError.NoTarget -> R.string.sprint_support_target_required
                        },
                    ),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("support-form-error"),
                )
            }
            if (state.registered) {
                Text(stringResource(R.string.support_registered), modifier = Modifier.testTag("support-registered"))
            }
            QlicButton(
                text = stringResource(if (state.isSubmitting) R.string.common_saving else R.string.support_submit),
                onClick = onSubmit,
                enabled = !state.isSubmitting && !state.isLoading && !state.isLoadingTargets,
                modifier = Modifier.testTag("support-submit"),
            )
        }
    }
}

@Composable
private fun IncidentCard(incident: Incident, onOpen: () -> Unit) {
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth().testTag("incident-${incident.id}")) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(incident.state.labelResource()),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(incident.description)
            Text(incident.registeredAt.take(10), style = MaterialTheme.typography.bodySmall)
            incident.resolution?.let {
                Text(stringResource(R.string.support_resolution, it), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun IncidentDialog(
    detail: IncidentDetailUiState,
    canRequestVisit: Boolean,
    isRequesting: Boolean,
    invalidVisit: Boolean,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    onRequestVisit: (String, String, String, String) -> Unit,
) {
    var date by rememberSaveable(detail.id) { mutableStateOf("") }
    var from by rememberSaveable(detail.id) { mutableStateOf("") }
    var to by rememberSaveable(detail.id) { mutableStateOf("") }
    var notes by rememberSaveable(detail.id) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!isRequesting) onClose() },
        title = { Text(stringResource(R.string.sprint_support_detail)) },
        text = {
            Column(
                Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (detail.isLoading) CircularProgressIndicator()
                detail.error?.let { error ->
                    Text(stringResource(error.messageResource()), color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = onRetry, enabled = !isRequesting) {
                        Text(stringResource(R.string.sprint_retry))
                    }
                }
                detail.incident?.let { incident ->
                    Text(incident.description)
                    Text(stringResource(incident.state.labelResource()))
                    incident.resolution?.let { Text(stringResource(R.string.support_resolution, it)) }
                    incident.technicalVisit?.let { visit ->
                        Text("${visit.preferredDate} · ${visit.fromTime.take(5)} – ${visit.toTime.take(5)}")
                        visit.scheduledAt?.let { Text(it.replace('T', ' ').take(16)) }
                        visit.technicianName?.let { Text(it) }
                    }
                    Text(stringResource(R.string.sprint_support_progress), style = MaterialTheme.typography.titleSmall)
                    if (detail.history.isEmpty() && detail.error == null && !detail.isLoading) {
                        Text(stringResource(R.string.sprint_support_progress_empty))
                    }
                    detail.history.forEach { change ->
                        val label = stringResource(change.state.labelResource())
                        Text("${change.occurredAt.take(10)} · $label")
                        change.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                    if (canRequestVisit && incident.state == IncidentState.Pending && !detail.isLoading) {
                        Text(stringResource(R.string.sprint_support_visit), style = MaterialTheme.typography.titleSmall)
                        QlicTextField(date, { date = it }, stringResource(R.string.sprint_support_visit_date))
                        QlicTextField(from, { from = it }, stringResource(R.string.sprint_support_visit_from))
                        QlicTextField(to, { to = it }, stringResource(R.string.sprint_support_visit_to))
                        QlicTextField(notes, { notes = it }, stringResource(R.string.sprint_support_visit_notes))
                        if (invalidVisit) {
                            Text(
                                stringResource(R.string.sprint_support_visit_invalid),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        QlicButton(
                            text = stringResource(if (isRequesting) R.string.common_saving else R.string.sprint_support_visit),
                            onClick = { onRequestVisit(date, from, to, notes) },
                            enabled = !isRequesting,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onClose, enabled = !isRequesting) {
                Text(stringResource(R.string.sprint_close))
            }
        },
    )
}

private fun IncidentState.labelResource(): Int = when (this) {
    IncidentState.Pending -> R.string.support_state_pending
    IncidentState.VisitRequested -> R.string.support_state_visit
    IncidentState.InProgress -> R.string.support_state_progress
    IncidentState.Resolved -> R.string.support_state_resolved
    IncidentState.Unknown -> R.string.support_state_unknown
}

private fun IncidentTarget.labelResource(): Int = when (this) {
    IncidentTarget.Device -> R.string.sprint_support_device
    IncidentTarget.WaterPoint -> R.string.sprint_support_water_point
    IncidentTarget.Alert -> R.string.sprint_support_alert
}

private fun SupportError.messageResource(): Int = when (this) {
    SupportError.Network -> R.string.support_error_network
    SupportError.Unauthorized -> R.string.support_error_session
    SupportError.Forbidden -> R.string.sprint_error_forbidden
    SupportError.VisitForbidden -> R.string.sprint_support_visit_forbidden
    SupportError.Conflict -> R.string.sprint_support_conflict
    SupportError.Server -> R.string.support_error_server
}
