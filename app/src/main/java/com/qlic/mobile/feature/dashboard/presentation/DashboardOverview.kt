package com.qlic.mobile.feature.dashboard.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.qlic.mobile.R
import java.text.NumberFormat

@Composable
internal fun DashboardOverview(state: DashboardUiState, number: NumberFormat) {
    val monitoring = state.telemetry?.data?.dashboard
    val readings = monitoring?.takeIf { it.lastReadingAt != null }
    val activeAlerts = state.alerts.data?.open

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricTile(
                label = stringResource(R.string.dashboard_metric_today),
                value = readings?.let { stringResource(R.string.dashboard_metric_liters, number.format(it.todayLiters)) },
                icon = DashboardMetricIcon.Water,
                tag = "dashboard-today-liters",
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            MetricTile(
                label = stringResource(R.string.dashboard_metric_flow),
                value = readings?.let {
                    stringResource(R.string.dashboard_metric_liters_per_minute, number.format(it.currentFlowLitersPerMinute))
                },
                icon = DashboardMetricIcon.Flow,
                tag = "dashboard-current-flow",
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricTile(
                label = stringResource(R.string.dashboard_metric_pressure),
                value = readings?.averagePressureBar?.let {
                    stringResource(R.string.dashboard_metric_bar, number.format(it))
                },
                icon = DashboardMetricIcon.Pressure,
                tag = "dashboard-average-pressure",
                supportingText = if (readings != null && readings.averagePressureBar == null) {
                    stringResource(R.string.monitoring_no_pressure)
                } else {
                    null
                },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            MetricTile(
                label = stringResource(R.string.dashboard_metric_active_alerts),
                value = activeAlerts?.let { number.format(it) },
                icon = DashboardMetricIcon.Alert,
                tag = "dashboard-alert-open",
                emphasized = activeAlerts != null && activeAlerts > 0,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String?,
    icon: DashboardMetricIcon,
    tag: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    emphasized: Boolean = false,
) {
    val color = if (emphasized) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    DashboardCard(modifier = modifier, contentPadding = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Canvas(
                modifier = Modifier
                    .size(30.dp)
                    .background(color.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                    .padding(7.dp),
            ) {
                val unit = size.width / 16f
                fun point(x: Float, y: Float) = Offset(x * unit, y * unit)
                fun segment(x1: Float, y1: Float, x2: Float, y2: Float) {
                    drawLine(color, point(x1, y1), point(x2, y2), 1.4f * unit, StrokeCap.Round)
                }
                val stroke = Stroke(width = 1.4f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
                when (icon) {
                    DashboardMetricIcon.Water -> drawPath(
                        Path().apply {
                            moveTo(8f * unit, unit)
                            cubicTo(8f * unit, unit, 3.5f * unit, 6.5f * unit, 3.5f * unit, 10f * unit)
                            cubicTo(3.5f * unit, 16f * unit, 12.5f * unit, 16f * unit, 12.5f * unit, 10f * unit)
                            cubicTo(12.5f * unit, 6.5f * unit, 8f * unit, unit, 8f * unit, unit)
                            close()
                        },
                        color,
                        style = stroke,
                    )
                    DashboardMetricIcon.Flow -> {
                        segment(2f, 5f, 14f, 5f)
                        segment(14f, 5f, 11f, 2f)
                        segment(14f, 5f, 11f, 8f)
                        segment(14f, 11f, 2f, 11f)
                        segment(2f, 11f, 5f, 8f)
                        segment(2f, 11f, 5f, 14f)
                    }
                    DashboardMetricIcon.Pressure -> {
                        drawCircle(color, radius = 6.5f * unit, style = stroke)
                        segment(5f, 11f, 11f, 11f)
                        segment(8f, 8f, 11f, 5f)
                        drawCircle(color, radius = unit, center = point(8f, 8f))
                    }
                    DashboardMetricIcon.Alert -> {
                        drawPath(
                            Path().apply {
                                moveTo(8f * unit, 1.5f * unit)
                                lineTo(14.8f * unit, 13.5f * unit)
                                lineTo(1.2f * unit, 13.5f * unit)
                                close()
                            },
                            color,
                            style = stroke,
                        )
                        segment(8f, 6f, 8f, 9f)
                        drawCircle(color, radius = 0.7f * unit, center = point(8f, 11.3f))
                    }
                }
            }
        }
        Text(
            text = value ?: "—",
            modifier = if (value == null) Modifier else Modifier.testTag(tag),
            style = MaterialTheme.typography.headlineMedium,
            color = when {
                value == null -> MaterialTheme.colorScheme.onSurfaceVariant
                emphasized -> color
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
        supportingText?.let {
            Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        }
    }
}

private enum class DashboardMetricIcon { Water, Flow, Pressure, Alert }
