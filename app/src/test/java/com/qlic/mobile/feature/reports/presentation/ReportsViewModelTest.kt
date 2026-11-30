package com.qlic.mobile.feature.reports.presentation

import com.qlic.mobile.feature.reports.data.PeriodComparisonDto
import com.qlic.mobile.feature.reports.data.PeriodReportDto
import com.qlic.mobile.feature.reports.data.ReportsApi
import com.qlic.mobile.feature.reports.data.TariffDto
import com.qlic.mobile.feature.reports.data.SustainabilityGoalDto
import com.qlic.mobile.feature.reports.data.UpdateGoalRequest
import com.qlic.mobile.feature.reports.data.UpdateTariffRequest
import java.io.IOException
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class ReportsViewModelTest {
    @Test
    fun rangeIsSentToBothEndpointsAndNoReadingsStayDistinctFromAnError() = runTest {
        val api = FakeReportsApi()
        val viewModel = ReportsViewModel(api, StandardTestDispatcher(testScheduler)) {
            LocalDate.of(2026, 11, 25)
        }

        viewModel.submit("2026-10-01", "2026-10-15")
        advanceUntilIdle()

        assertEquals(listOf("2026-10-01" to "2026-10-15"), api.periodRequests)
        assertEquals(api.periodRequests, api.comparisonRequests)
        assertFalse(requireNotNull(viewModel.state.value.period).hasData)
        assertFalse(requireNotNull(viewModel.state.value.comparison).comparable)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun invertedRangeDoesNotStartARequest() = runTest {
        val api = FakeReportsApi()
        val viewModel = ReportsViewModel(api, StandardTestDispatcher(testScheduler))
        viewModel.submit("2026-11-25", "2026-11-24")
        advanceUntilIdle()

        assertEquals(ReportsError.InvalidRange, viewModel.state.value.error)
        assertEquals(emptyList<Pair<String, String>>(), api.periodRequests)
        assertEquals(emptyList<Pair<String, String>>(), api.comparisonRequests)
    }

    @Test
    fun comparisonFailureDoesNotHideThePeriodReport() = runTest {
        val api = FakeReportsApi(comparisonFails = true)
        val viewModel = ReportsViewModel(api, StandardTestDispatcher(testScheduler))
        viewModel.submit("2026-11-01", "2026-11-25")
        advanceUntilIdle()

        assertEquals("2026-11-01", viewModel.state.value.period?.from)
        assertNull(viewModel.state.value.comparison)
        assertEquals(ReportsError.Network, viewModel.state.value.error)
    }

    @Test
    fun savesTariffAndMonthlyGoalWithoutReloadingTheReport() = runTest {
        val api = FakeReportsApi()
        val viewModel = ReportsViewModel(api, StandardTestDispatcher(testScheduler)) {
            LocalDate.of(2026, 11, 25)
        }

        viewModel.saveTariff("COMMERCIAL", "4.20")
        advanceUntilIdle()
        viewModel.saveGoal("20")
        advanceUntilIdle()

        assertEquals("COMMERCIAL", requireNotNull(viewModel.state.value.tariff).category)
        assertEquals(BigDecimal("4.20"), requireNotNull(viewModel.state.value.tariff).pricePerCubicMeter)
        assertEquals("2026-11", api.goalMonth)
        assertEquals(20, requireNotNull(viewModel.state.value.goal).reductionPercentage)
        assertNull(viewModel.state.value.settingsError)
    }

    private class FakeReportsApi(private val comparisonFails: Boolean = false) : ReportsApi {
        val periodRequests = mutableListOf<Pair<String, String>>()
        val comparisonRequests = mutableListOf<Pair<String, String>>()
        var goalMonth: String? = null

        override suspend fun getPeriod(from: String, to: String): Response<PeriodReportDto> {
            periodRequests += from to to
            return Response.success(PeriodReportDto(from, to, false, BigDecimal.ZERO, null, emptyList()))
        }

        override suspend fun getComparison(from: String, to: String): Response<PeriodComparisonDto> {
            comparisonRequests += from to to
            if (comparisonFails) throw IOException()
            return Response.success(
                PeriodComparisonDto(from, to, BigDecimal.ZERO, from, to, BigDecimal.ZERO, false, null, null),
            )
        }

        override suspend fun getTariff(): Response<TariffDto> =
            Response.success(TariffDto("DOMESTIC", BigDecimal("2.50"), false))

        override suspend fun updateTariff(request: UpdateTariffRequest): Response<TariffDto> =
            Response.success(TariffDto(request.category, request.customPricePerCubicMeter ?: BigDecimal("2.50"), request.customPricePerCubicMeter != null))

        override suspend fun getGoal(month: String): Response<SustainabilityGoalDto> =
            Response.success(goal(month, 10))

        override suspend fun updateGoal(month: String, request: UpdateGoalRequest): Response<SustainabilityGoalDto> {
            goalMonth = month
            return Response.success(goal(month, request.reductionPercentage))
        }

        private fun goal(month: String, reduction: Int) = SustainabilityGoalDto(
            month = month,
            reductionPercentage = reduction,
            baselineLiters = BigDecimal("1000"),
            targetLiters = BigDecimal("900"),
            consumedLiters = BigDecimal("300"),
            targetUsedPercentage = BigDecimal("33"),
            monthElapsedPercentage = BigDecimal("25"),
            status = "ON_TRACK",
            message = "On track",
        )
    }
}
