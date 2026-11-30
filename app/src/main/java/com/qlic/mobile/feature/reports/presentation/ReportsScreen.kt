package com.qlic.mobile.feature.reports.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qlic.mobile.R
import com.qlic.mobile.core.designsystem.FeatureError
import com.qlic.mobile.feature.reports.data.PeriodComparisonDto
import com.qlic.mobile.feature.reports.data.PeriodReportDto
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Currency
import java.util.Locale

@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel,
    onOpenActivityHours: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.loadIfNeeded() }

    var showPicker by rememberSaveable { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.reports_sprint_title), style = MaterialTheme.typography.headlineMedium)
        Text(
            stringResource(
                R.string.reports_sprint_range,
                state.from.reportDate(locale),
                state.to.reportDate(locale),
            ),
            style = MaterialTheme.typography.bodyLarge,
        )
        OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.testTag("reports-range-picker")) {
            Text(stringResource(R.string.reports_sprint_change_range))
        }

        if (state.isLoading) {
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).testTag("reports-loading"))
        }
        val error = state.error
        if (error == ReportsError.InvalidRange) {
            Text(
                stringResource(R.string.reports_sprint_invalid_range),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("reports-invalid-range"),
            )
        } else if (error != null) {
            FeatureError(
                message = stringResource(error.messageRes()),
                onRetry = viewModel::retry,
                tag = "reports-error",
            )
        }
        state.period?.let { PeriodReportCard(it, locale) }
        state.comparison?.let { PeriodComparisonCard(it, locale) }
        ReportSettingsCard(
            tariff = state.tariff,
            goal = state.goal,
            error = state.settingsError,
            onSaveTariff = viewModel::saveTariff,
            onSaveGoal = viewModel::saveGoal,
        )

        OutlinedButton(onClick = onOpenActivityHours, modifier = Modifier.testTag("reports-activity-hours")) {
            Text(stringResource(R.string.reports_sprint_activity_hours))
        }
    }

    if (showPicker) {
        ReportRangeDialog(
            from = state.from,
            to = state.to,
            onDismiss = { showPicker = false },
            onApply = { from, to ->
                showPicker = false
                viewModel.submit(from.toString(), to.toString())
            },
        )
    }
}

@Composable
private fun ReportSettingsCard(
    tariff: com.qlic.mobile.feature.reports.data.TariffDto?,
    goal: com.qlic.mobile.feature.reports.data.SustainabilityGoalDto?,
    error: ReportsError?,
    onSaveTariff: (String, String) -> Unit,
    onSaveGoal: (String) -> Unit,
) {
    var category by rememberSaveable(tariff?.category) { mutableStateOf(tariff?.category ?: "DOMESTIC") }
    var price by rememberSaveable(tariff?.pricePerCubicMeter) { mutableStateOf(tariff?.pricePerCubicMeter?.toPlainString().orEmpty()) }
    var reduction by rememberSaveable(goal?.reductionPercentage) { mutableStateOf(goal?.reductionPercentage?.toString().orEmpty()) }
    Card(Modifier.fillMaxWidth().testTag("reports-settings")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.reports_sprint_settings), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.reports_sprint_tariff_current, tariff?.pricePerCubicMeter?.toPlainString() ?: "–"))
            OutlinedTextField(category, { category = it }, label = { Text(stringResource(R.string.reports_sprint_tariff_category)) }, singleLine = true)
            OutlinedTextField(price, { price = it }, label = { Text(stringResource(R.string.reports_sprint_tariff_price)) }, singleLine = true)
            OutlinedButton(onClick = { onSaveTariff(category, price) }) {
                Text(stringResource(R.string.reports_sprint_save_tariff))
            }
            Text(stringResource(R.string.reports_sprint_goal_current, goal?.reductionPercentage ?: 0))
            OutlinedTextField(reduction, { reduction = it }, label = { Text(stringResource(R.string.reports_sprint_goal_percentage)) }, singleLine = true)
            OutlinedButton(onClick = { onSaveGoal(reduction) }) {
                Text(stringResource(R.string.reports_sprint_save_goal))
            }
            if (error != null) {
                Text(stringResource(error.messageRes()), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportRangeDialog(
    from: LocalDate,
    to: LocalDate,
    onDismiss: () -> Unit,
    onApply: (LocalDate, LocalDate) -> Unit,
) {
    val picker = rememberDateRangePickerState(
        initialSelectedStartDateMillis = from.toEpochDay() * MILLIS_IN_DAY,
        initialSelectedEndDateMillis = to.toEpochDay() * MILLIS_IN_DAY,
    )
    val start = picker.selectedStartDateMillis
    val end = picker.selectedEndDateMillis
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = start != null && end != null,
                onClick = {
                    if (start != null && end != null) {
                        onApply(
                            LocalDate.ofEpochDay(Math.floorDiv(start, MILLIS_IN_DAY)),
                            LocalDate.ofEpochDay(Math.floorDiv(end, MILLIS_IN_DAY)),
                        )
                    }
                },
            ) {
                Text(stringResource(R.string.reports_sprint_apply_range))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.sprint_cancel)) }
        },
    ) {
        DateRangePicker(state = picker, modifier = Modifier.heightIn(max = 460.dp))
    }
}

@Composable
private fun PeriodReportCard(report: PeriodReportDto, locale: Locale) {
    Card(Modifier.fillMaxWidth().testTag("reports-period")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.reports_sprint_period), style = MaterialTheme.typography.titleMedium)
            if (!report.hasData) {
                Text(stringResource(R.string.reports_sprint_no_readings), Modifier.testTag("reports-empty"))
                return@Column
            }
            Text(
                stringResource(R.string.reports_sprint_liters, report.totalLiters.toDouble()),
                style = MaterialTheme.typography.headlineSmall,
            )
            report.estimatedCost?.let { cost ->
                val formattedCost = runCatching {
                    NumberFormat.getCurrencyInstance(locale).apply {
                        currency = Currency.getInstance(cost.currency)
                    }.format(cost.amount)
                }.getOrElse { "${cost.currency} ${cost.amount.toPlainString()}" }
                Text(stringResource(R.string.reports_sprint_cost, formattedCost))
            }
            if (report.byWaterPoint.isNotEmpty()) {
                Text(stringResource(R.string.reports_sprint_by_point), style = MaterialTheme.typography.titleSmall)
                report.byWaterPoint.forEach { point ->
                    Text(
                        stringResource(
                            R.string.reports_sprint_point_liters,
                            point.waterPointName ?: stringResource(R.string.reports_sprint_point_fallback),
                            point.liters.toDouble(),
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun PeriodComparisonCard(comparison: PeriodComparisonDto, locale: Locale) {
    Card(Modifier.fillMaxWidth().testTag("reports-comparison")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.reports_sprint_comparison), style = MaterialTheme.typography.titleMedium)
            if (!comparison.comparable) {
                Text(stringResource(R.string.reports_sprint_no_comparison))
                return@Column
            }
            Text(
                stringResource(
                    R.string.reports_sprint_comparison_row,
                    LocalDate.parse(comparison.currentFrom).reportDate(locale),
                    LocalDate.parse(comparison.currentTo).reportDate(locale),
                    comparison.currentLiters.toDouble(),
                ),
            )
            Text(
                stringResource(
                    R.string.reports_sprint_comparison_row,
                    LocalDate.parse(comparison.previousFrom).reportDate(locale),
                    LocalDate.parse(comparison.previousTo).reportDate(locale),
                    comparison.previousLiters.toDouble(),
                ),
            )
            if (comparison.variationLiters != null && comparison.variationPercentage != null) {
                Text(
                    stringResource(
                        R.string.reports_sprint_variation,
                        comparison.variationLiters.toDouble(),
                        comparison.variationPercentage.toDouble(),
                    ),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}

private fun LocalDate.reportDate(locale: Locale): String =
    format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

private fun ReportsError.messageRes(): Int = when (this) {
    ReportsError.InvalidRange -> R.string.reports_sprint_invalid_range
    ReportsError.Network -> R.string.sprint_network_error
    ReportsError.Unauthorized -> R.string.sprint_session_error
    ReportsError.Forbidden -> R.string.sprint_forbidden
    ReportsError.Server -> R.string.reports_sprint_error
}

private const val MILLIS_IN_DAY = 86_400_000L
