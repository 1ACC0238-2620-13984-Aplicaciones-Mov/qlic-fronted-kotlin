package com.qlic.mobile.feature.reports.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qlic.mobile.core.network.ApiResult
import com.qlic.mobile.core.network.apiCall
import com.qlic.mobile.feature.reports.data.PeriodComparisonDto
import com.qlic.mobile.feature.reports.data.PeriodReportDto
import com.qlic.mobile.feature.reports.data.ReportsApi
import com.qlic.mobile.feature.reports.data.SustainabilityGoalDto
import com.qlic.mobile.feature.reports.data.TariffDto
import com.qlic.mobile.feature.reports.data.UpdateGoalRequest
import com.qlic.mobile.feature.reports.data.UpdateTariffRequest
import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ReportsError { InvalidRange, Network, Unauthorized, Forbidden, Server }

data class ReportsUiState(
    val from: LocalDate,
    val to: LocalDate,
    val isLoading: Boolean = false,
    val period: PeriodReportDto? = null,
    val comparison: PeriodComparisonDto? = null,
    val tariff: TariffDto? = null,
    val goal: SustainabilityGoalDto? = null,
    val error: ReportsError? = null,
    val settingsError: ReportsError? = null,
)

class ReportsViewModel(
    private val api: ReportsApi,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    today: () -> LocalDate = LocalDate::now,
) : ViewModel() {
    private val currentDate = today()
    private val _state = MutableStateFlow(ReportsUiState(currentDate.withDayOfMonth(1), currentDate))
    val state = _state.asStateFlow()
    private var loadJob: Job? = null

    fun loadIfNeeded() {
        if (loadJob == null && _state.value.error == null) retry()
    }

    fun submit(from: String, to: String) {
        val start = runCatching { LocalDate.parse(from) }.getOrNull()
        val end = runCatching { LocalDate.parse(to) }.getOrNull()
        if (start == null || end == null || end < start || ChronoUnit.DAYS.between(start, end) > 366) {
            loadJob?.cancel()
            _state.update { it.copy(isLoading = false, error = ReportsError.InvalidRange) }
            return
        }
        load(start, end)
    }

    fun retry() {
        val current = _state.value
        load(current.from, current.to)
    }

    fun saveTariff(category: String, customPrice: String) {
        val normalizedCategory = category.trim().uppercase()
        val price = customPrice.trim().takeIf { it.isNotEmpty() }?.toBigDecimalOrNull()
        if (normalizedCategory !in setOf("DOMESTIC", "COMMERCIAL") || (price != null && price <= BigDecimal.ZERO)) {
            _state.update { it.copy(settingsError = ReportsError.InvalidRange) }
            return
        }
        viewModelScope.launch(dispatcher) {
            val result = apiCall { api.updateTariff(UpdateTariffRequest(normalizedCategory, price)) }
            _state.update {
                it.copy(
                    tariff = (result as? ApiResult.Success)?.value ?: it.tariff,
                    settingsError = result.asError(),
                )
            }
        }
    }

    fun saveGoal(reduction: String) {
        val value = reduction.trim().toIntOrNull()
        if (value !in 1..90) {
            _state.update { it.copy(settingsError = ReportsError.InvalidRange) }
            return
        }
        val month = _state.value.from.withDayOfMonth(1).toString().take(7)
        viewModelScope.launch(dispatcher) {
            val result = apiCall { api.updateGoal(month, UpdateGoalRequest(requireNotNull(value))) }
            _state.update {
                it.copy(
                    goal = (result as? ApiResult.Success)?.value ?: it.goal,
                    settingsError = result.asError(),
                )
            }
        }
    }

    private fun load(from: LocalDate, to: LocalDate) {
        loadJob?.cancel()
        _state.value = ReportsUiState(from, to, isLoading = true)
        loadJob = viewModelScope.launch(dispatcher) {
            val reportRequest = async { apiCall { api.getPeriod(from.toString(), to.toString()) } }
            val comparisonRequest = async { apiCall { api.getComparison(from.toString(), to.toString()) } }
            val tariffRequest = async { apiCall { api.getTariff() } }
            val goalRequest = async { apiCall { api.getGoal(from.withDayOfMonth(1).toString().take(7)) } }
            val report = reportRequest.await()
            val comparison = comparisonRequest.await()
            val tariff = tariffRequest.await()
            val goal = goalRequest.await()
            _state.value = ReportsUiState(
                from = from,
                to = to,
                period = (report as? ApiResult.Success)?.value,
                comparison = (comparison as? ApiResult.Success)?.value,
                tariff = (tariff as? ApiResult.Success)?.value,
                goal = (goal as? ApiResult.Success)?.value,
                error = report.asError() ?: comparison.asError(),
                settingsError = tariff.asError() ?: goal.asError().takeUnless { it == ReportsError.Server },
            )
        }
    }
}

private fun ApiResult<*>.asError(): ReportsError? = when (this) {
    is ApiResult.Success -> null
    ApiResult.NetworkError -> ReportsError.Network
    ApiResult.Unauthorized -> ReportsError.Unauthorized
    is ApiResult.Failure -> when (statusCode) {
        400 -> ReportsError.InvalidRange
        403 -> ReportsError.Forbidden
        else -> ReportsError.Server
    }
    ApiResult.Empty -> ReportsError.Server
}
