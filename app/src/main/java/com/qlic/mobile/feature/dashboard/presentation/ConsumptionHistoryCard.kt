package com.qlic.mobile.feature.dashboard.presentation

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.qlic.mobile.R
import com.qlic.mobile.feature.dashboard.data.ConsumptionHistory
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

@Composable
internal fun ConsumptionHistoryCard(
    section: DashboardSection<ConsumptionHistory>,
    number: NumberFormat,
    locale: Locale,
    onRetry: () -> Unit,
) {
    DashboardCard(title = stringResource(R.string.dashboard_history_title)) {
        Text(
            stringResource(R.string.dashboard_history_period),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        when {
            section.isLoading -> SectionLoading("dashboard-history-loading")
            section.error != null -> SectionError(
                stringResource(
                    when (section.error) {
                        DashboardError.Network -> R.string.dashboard_history_offline
                        DashboardError.Server -> R.string.dashboard_history_error
                        else -> section.error.telemetryErrorResource()
                    },
                ),
                onRetry,
            )
            section.data == null || section.data.days.isEmpty() -> Text(
                stringResource(R.string.dashboard_history_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            else -> ConsumptionChart(section.data, number, locale)
        }
    }
}

@Composable
private fun ConsumptionChart(history: ConsumptionHistory, number: NumberFormat, locale: Locale) {
    val maximum = history.days.maxOf { it.liters }.takeIf { it > 0.0 } ?: 1.0
    val span = ChronoUnit.DAYS.between(history.from, history.to).coerceAtLeast(1)
    val shortDate = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMd"), locale)
    val fullDate = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    val description = history.days.joinToString("\n") { day ->
        val value = number.format(day.liters)
        "${day.date.format(fullDate)} · $value L"
    }
    val accent = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            modifier = Modifier.height(112.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                stringResource(R.string.dashboard_metric_liters, number.format(maximum)),
                style = MaterialTheme.typography.labelSmall,
                color = axisColor,
            )
            Text(number.format(0), style = MaterialTheme.typography.labelSmall, color = axisColor)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .testTag("dashboard-consumption-chart")
                    .semantics { contentDescription = description },
            ) {
                val inset = 5.dp.toPx()
                val base = size.height - inset
                val height = size.height - inset * 2
                val width = size.width - inset * 2
                repeat(4) { line ->
                    val y = inset + height * line / 3
                    drawLine(grid, Offset(inset, y), Offset(size.width - inset, y), strokeWidth = 1.dp.toPx())
                }
                val points = history.days.map { day ->
                    val daysSinceStart = ChronoUnit.DAYS.between(history.from, day.date)
                    Offset(inset + width * daysSinceStart.toFloat() / span.toFloat(), base - height * (day.liters / maximum).toFloat())
                }
                val fill = Brush.verticalGradient(listOf(accent.copy(alpha = 0.17f), accent.copy(alpha = 0.02f)))
                points.zipWithNext().forEachIndexed { index, (start, end) ->
                    if (history.days[index].date.plusDays(1) == history.days[index + 1].date) {
                        val area = Path().apply {
                            moveTo(start.x, base)
                            lineTo(start.x, start.y)
                            lineTo(end.x, end.y)
                            lineTo(end.x, base)
                            close()
                        }
                        drawPath(area, fill)
                        drawLine(accent, start, end, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                    }
                }
                points.forEach { drawCircle(accent, radius = 3.dp.toPx(), center = it) }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(history.from, history.from.plusDays(span / 2), history.to).forEach { date ->
                    Text(date.format(shortDate), color = axisColor, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
