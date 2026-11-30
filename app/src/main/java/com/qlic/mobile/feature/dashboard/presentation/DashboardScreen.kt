package com.qlic.mobile.feature.dashboard.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qlic.mobile.R
import com.qlic.mobile.core.designsystem.UnavailableFeature
import com.qlic.mobile.feature.dashboard.data.MonitoringDashboard
import com.qlic.mobile.feature.subscriptions.domain.Plan
import java.text.NumberFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onRetryDevices: () -> Unit,
    onRetryAlerts: () -> Unit,
    onRetrySubscription: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectLocation: (String?) -> Unit = {},
    onRetryTelemetry: () -> Unit = {},
) {
    val locale = LocalConfiguration.current.locales[0]
    val number = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 2 }
    val date = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withLocale(locale)
    fun displayTime(timestamp: String): String =
        runCatching { LocalDateTime.parse(timestamp).format(date) }.getOrDefault(timestamp)

    Box(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(R.string.dashboard_eyebrow),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.2.sp),
                )
                Text(
                    stringResource(R.string.dashboard_monitoring_title),
                    modifier = Modifier.widthIn(max = 290.dp),
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 27.sp, lineHeight = 32.sp),
                )
                state.locations.firstOrNull { it.id == state.selectedLocationId }?.let {
                    Text(it.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            DashboardOverview(state, number)

            val snapshot = state.telemetry?.data
            if (snapshot?.isOffline == true) {
                Text(
                    stringResource(R.string.monitoring_cached, displayTime(snapshot.dashboard.generatedAt)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("dashboard-cached"),
                )
            }

            state.history?.let { ConsumptionHistoryCard(it, number, locale, onRetryTelemetry) }

            state.telemetry?.let { telemetry ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val allLocations = stringResource(R.string.monitoring_all_locations)
                        if (state.locations.isNotEmpty()) {
                            MonitoringDropdown(
                                label = state.locations.firstOrNull { it.id == state.selectedLocationId }?.name ?: allLocations,
                                choices = listOf(null to allLocations) + state.locations.map { it.id to it.name },
                                onSelect = onSelectLocation,
                                modifier = Modifier.weight(1f).testTag("dashboard-location"),
                            )
                        } else {
                            Text(
                                allLocations,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        TextButton(onClick = onRetryTelemetry) {
                            Text(stringResource(R.string.dashboard_refresh))
                        }
                    }
                    if (state.locationError != null) {
                        Text(
                            stringResource(R.string.monitoring_location_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    when {
                        telemetry.isLoading -> SectionLoading("dashboard-telemetry-loading")
                        telemetry.error != null -> Text(
                            stringResource(telemetry.error.telemetryErrorResource()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        snapshot?.dashboard?.lastReadingAt != null -> {
                            Text(
                                stringResource(R.string.monitoring_month, number.format(snapshot.dashboard.monthLiters)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                stringResource(
                                    R.string.monitoring_last_reading,
                                    displayTime(snapshot.dashboard.lastReadingAt),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            snapshot?.dashboard?.let { WaterPointsCard(it, number) }

            DashboardDetails(state, onRetryDevices, onRetryAlerts, onRetrySubscription)

            if (state.telemetry == null) {
                UnavailableFeature(
                    title = stringResource(R.string.telemetry_unavailable_title),
                    description = stringResource(R.string.telemetry_unavailable_body),
                )
            }
        }
    }
}

@Composable
private fun WaterPointsCard(dashboard: MonitoringDashboard, number: NumberFormat) {
    DashboardCard(stringResource(R.string.monitoring_water_points)) {
        if (dashboard.waterPoints.isEmpty()) {
            Text(stringResource(R.string.monitoring_no_points), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        dashboard.waterPoints.forEachIndexed { index, point ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(point.name, style = MaterialTheme.typography.titleSmall)
                point.locationName?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (point.lastReadingAt == null) {
                    Text(stringResource(R.string.monitoring_no_readings), style = MaterialTheme.typography.bodySmall)
                } else {
                    Text(stringResource(R.string.monitoring_today, number.format(point.todayLiters)))
                    Text(stringResource(R.string.monitoring_month, number.format(point.monthLiters)))
                    point.lastFlowLitersPerMinute?.let {
                        Text(stringResource(R.string.monitoring_flow, number.format(it)))
                    }
                    point.lastPressureBar?.let {
                        Text(stringResource(R.string.monitoring_pressure, number.format(it)))
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardDetails(
    state: DashboardUiState,
    onRetryDevices: () -> Unit,
    onRetryAlerts: () -> Unit,
    onRetrySubscription: () -> Unit,
) {
    if (state.telemetry?.error == null) DashboardCard(stringResource(R.string.dashboard_devices_section)) {
        when {
            state.devices.isLoading -> SectionLoading("dashboard-devices-loading")
            state.devices.error != null -> SectionError(
                stringResource(R.string.dashboard_devices_error),
                onRetryDevices,
            )
            else -> state.devices.data?.let { metrics ->
                MetricsRow(
                    listOf(
                        MetricItem(R.string.dashboard_devices_total, metrics.total, "dashboard-device-total"),
                        MetricItem(R.string.dashboard_devices_online, metrics.online, "dashboard-device-online"),
                        MetricItem(R.string.dashboard_devices_attention, metrics.attentionRequired, "dashboard-device-attention"),
                    ),
                )
            }
        }
    }

    DashboardCard(stringResource(R.string.dashboard_alerts_section)) {
        when {
            state.alerts.isLoading -> SectionLoading("dashboard-alerts-loading")
            state.alerts.error != null -> SectionError(stringResource(R.string.dashboard_alerts_error), onRetryAlerts)
            else -> state.alerts.data?.let { metrics ->
                MetricsRow(
                    listOf(
                        MetricItem(R.string.dashboard_alerts_critical, metrics.critical, "dashboard-alert-critical"),
                        MetricItem(R.string.dashboard_alerts_acknowledged, metrics.acknowledged, "dashboard-alert-acknowledged"),
                    ),
                )
            }
        }
    }

    DashboardCard(stringResource(R.string.dashboard_subscription_section)) {
        when {
            state.subscription.isLoading -> SectionLoading("dashboard-subscription-loading")
            state.subscription.error != null -> SectionError(
                stringResource(R.string.dashboard_subscription_error),
                onRetrySubscription,
            )
            state.subscription.data?.currentPlan == null -> Text(stringResource(R.string.dashboard_no_subscription))
            else -> {
                val metrics = checkNotNull(state.subscription.data)
                Text(
                    stringResource(checkNotNull(metrics.currentPlan).dashboardLabelResource()),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.testTag("dashboard-plan"),
                )
                Text(stringResource(R.string.dashboard_plan_capacity, metrics.maxWaterPointsAllowed))
            }
        }
    }
}

internal fun DashboardError.telemetryErrorResource(): Int = when (this) {
    DashboardError.Network -> R.string.monitoring_network_error
    DashboardError.Unauthorized -> R.string.devices_error_session
    DashboardError.Forbidden -> R.string.monitoring_forbidden
    DashboardError.Server -> R.string.monitoring_telemetry_error
}

@Composable
internal fun DashboardCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    contentPadding: Dp = 14.dp,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outline),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            title?.let { Text(it, style = MaterialTheme.typography.titleLarge) }
            content()
        }
    }
}

@Composable
internal fun SectionLoading(tag: String) {
    CircularProgressIndicator(
        modifier = Modifier.testTag(tag).size(24.dp),
        strokeWidth = 2.dp,
    )
}

@Composable
internal fun SectionError(message: String, onRetry: () -> Unit) {
    Column {
        Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = onRetry) { Text(stringResource(R.string.dashboard_retry)) }
    }
}

private data class MetricItem(val label: Int, val value: Int, val tag: String)

@Composable
private fun MetricsRow(items: List<MetricItem>) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        items.forEach { item ->
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(item.label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    item.value.toString(),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.testTag(item.tag),
                )
            }
        }
    }
}

private fun Plan.dashboardLabelResource(): Int = when (this) {
    Plan.Trial -> R.string.subscription_plan_trial
    Plan.HomeBasic -> R.string.subscription_plan_home_basic
    Plan.HomePro -> R.string.subscription_plan_home_pro
    Plan.PymeBusiness -> R.string.subscription_plan_pyme_business
    Plan.PymeEnterprise -> R.string.subscription_plan_pyme_enterprise
    Plan.Unknown -> R.string.subscription_plan_unknown
}
