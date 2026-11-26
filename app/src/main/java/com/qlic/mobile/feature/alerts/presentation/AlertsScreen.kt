package com.qlic.mobile.feature.alerts.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.qlic.mobile.R
import com.qlic.mobile.core.designsystem.QlicButton
import com.qlic.mobile.core.designsystem.QlicError
import com.qlic.mobile.feature.alerts.domain.AlertState
import com.qlic.mobile.feature.alerts.domain.LeakAlert
import com.qlic.mobile.feature.alerts.domain.Urgency

@Composable
fun AlertsScreen(
    state: AlertsUiState,
    onRetry: () -> Unit,
    onFilterSelected: (AlertFilter) -> Unit,
    onAlertClick: (String) -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    canWrite: Boolean = true,
    pointNames: Map<String, String> = emptyMap(),
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.alerts_eyebrow),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(stringResource(R.string.alerts_title), style = MaterialTheme.typography.headlineMedium)
            }
            if (canWrite) TextButton(
                onClick = onSettingsClick,
                modifier = Modifier.testTag("alerts-settings"),
            ) {
                Text(stringResource(R.string.alerts_settings))
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AlertFilter.entries, key = AlertFilter::name) { filter ->
                FilterChip(
                    selected = state.selectedFilter == filter,
                    onClick = { onFilterSelected(filter) },
                    label = { Text(stringResource(filter.labelResource())) },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            }
        }

        when {
            state.isLoading -> CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .testTag("alerts-loading"),
            )
            state.error != null -> AlertsErrorContent(state.error, onRetry)
            state.filteredAlerts.isEmpty() -> AlertsEmptyContent(hasAlerts = state.alerts.isNotEmpty())
            else -> LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(state.filteredAlerts, key = LeakAlert::id) { alert ->
                    AlertCard(alert, pointNames[alert.waterPointId] ?: alert.waterPointId, onAlertClick)
                }
            }
        }
    }
}

@Composable
private fun AlertsEmptyContent(hasAlerts: Boolean) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(
                    if (hasAlerts) R.string.alerts_empty_filter_title else R.string.alerts_empty_title,
                ),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                stringResource(
                    if (hasAlerts) R.string.alerts_empty_filter_body else R.string.alerts_empty_body,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AlertsErrorContent(error: AlertsError, onRetry: () -> Unit) {
    val message = error.messageResource()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(message), color = MaterialTheme.colorScheme.error)
        QlicButton(stringResource(R.string.alerts_retry), onRetry)
    }
}

@Composable
private fun AlertCard(alert: LeakAlert, pointName: String, onAlertClick: (String) -> Unit) {
    OutlinedCard(
        onClick = { onAlertClick(alert.id) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                AlertUrgencyBadge(
                    urgency = alert.urgency,
                    modifier = Modifier.testTag("alert-urgency-${alert.id}"),
                )
                Text(
                    stringResource(alert.state.labelResource()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(stringResource(R.string.alerts_possible_leak), style = MaterialTheme.typography.titleMedium)
            Text(pointName, style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(
                    R.string.alerts_estimated_volume,
                    alert.estimatedVolumeLiters.stripTrailingZeros().toPlainString(),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

internal fun AlertFilter.labelResource(): Int = when (this) {
    AlertFilter.All -> R.string.alerts_filter_all
    AlertFilter.Open -> R.string.alerts_filter_open
    AlertFilter.Acknowledged -> R.string.alerts_filter_acknowledged
    AlertFilter.Critical -> R.string.alerts_filter_critical
    AlertFilter.Moderate -> R.string.alerts_filter_moderate
    AlertFilter.Informational -> R.string.alerts_filter_informational
}

internal fun Urgency.labelResource(): Int = when (this) {
    Urgency.Critical -> R.string.alerts_urgency_critical
    Urgency.Moderate -> R.string.alerts_urgency_moderate
    Urgency.Informational -> R.string.alerts_urgency_informational
    Urgency.Unknown -> R.string.alerts_urgency_unknown
}

@Composable
internal fun AlertUrgencyBadge(urgency: Urgency, modifier: Modifier = Modifier) {
    val (background, foreground) = when (urgency) {
        Urgency.Critical -> QlicError to Color.White
        Urgency.Moderate -> Color(0xFFFFF1CD) to Color(0xFF8A5100)
        Urgency.Informational -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        Urgency.Unknown -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(modifier = modifier, color = background, contentColor = foreground, shape = CircleShape) {
        Text(
            stringResource(urgency.labelResource()),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

internal fun AlertState.labelResource(): Int = when (this) {
    AlertState.Active -> R.string.alerts_state_active
    AlertState.Acknowledged -> R.string.alerts_state_acknowledged
    AlertState.Resolved -> R.string.alerts_state_resolved
    AlertState.Unknown -> R.string.alerts_state_unknown
}
