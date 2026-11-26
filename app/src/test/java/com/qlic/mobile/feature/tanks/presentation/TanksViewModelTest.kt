package com.qlic.mobile.feature.tanks.presentation

import com.qlic.mobile.core.network.ApiResult
import com.qlic.mobile.feature.dashboard.data.MonitoringLocation
import com.qlic.mobile.feature.tanks.data.SaveTankDto
import com.qlic.mobile.feature.tanks.data.TankDto
import com.qlic.mobile.feature.tanks.data.TankLevelDto
import com.qlic.mobile.feature.tanks.data.TanksApi
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class TanksViewModelTest {
    @Test
    fun tankWithoutReadingKeepsNullAndLoadsItsHistoryForThirtyDays() = runTest {
        val api = FakeTanksApi()
        val viewModel = viewModel(api)
        viewModel.reload()
        advanceUntilIdle()
        viewModel.openTank(tank.id)
        advanceUntilIdle()

        assertNull(viewModel.state.value.tanks.single().currentLevelPercentage)
        assertNull(viewModel.state.value.detail!!.tank?.currentLevelPercentage)
        assertEquals(emptyList<TankLevelDto>(), viewModel.state.value.detail?.levels)
        assertEquals(Triple(tank.id, "2026-10-27", "2026-11-25"), api.historyRequest)
    }

    @Test
    fun readOnlyInventoryCanBeListedButCannotSave() = runTest {
        val api = FakeTanksApi()
        val viewModel = viewModel(api, canWrite = false)
        viewModel.reload()
        advanceUntilIdle()
        viewModel.startCreate()
        viewModel.startEdit(tank)
        viewModel.saveTank()
        advanceUntilIdle()

        assertEquals(listOf(tank), viewModel.state.value.tanks)
        assertNull(viewModel.state.value.form)
        assertNull(api.updateRequest)
    }

    @Test
    fun anEmptyInventoryIsNotAnErrorAndUsesTheSelectedLocationFilter() = runTest {
        val api = FakeTanksApi(inventory = emptyList())
        val viewModel = viewModel(api)
        viewModel.reload()
        advanceUntilIdle()
        viewModel.selectLocation("location")
        advanceUntilIdle()

        assertEquals(listOf(null, "location"), api.requestedLocations)
        assertEquals(emptyList<TankDto>(), viewModel.state.value.tanks)
        assertNull(viewModel.state.value.inventoryError)
    }

    @Test
    fun editingTankPreservesItsDeviceAndAcceptsDecimalComma() = runTest {
        val api = FakeTanksApi()
        val viewModel = viewModel(api)
        viewModel.reload()
        advanceUntilIdle()
        viewModel.startEdit(tank)
        advanceUntilIdle()
        viewModel.updateForm(requireNotNull(viewModel.state.value.form).copy(capacity = "1250,5"))
        viewModel.saveTank()
        advanceUntilIdle()

        assertEquals(
            tank.id to SaveTankDto("location", "Main tank", BigDecimal("1250.5"), BigDecimal("20"), "sensor"),
            api.updateRequest,
        )
    }

    private fun TestScope.viewModel(api: FakeTanksApi, canWrite: Boolean = true) = TanksViewModel(
        api = api,
        canWrite = canWrite,
        locations = { ApiResult.Success(listOf(MonitoringLocation("location", "Home"))) },
        devices = { ApiResult.Success(emptyList()) },
        dispatcher = StandardTestDispatcher(testScheduler),
        today = { LocalDate.of(2026, 11, 25) },
    )

    private class FakeTanksApi(private val inventory: List<TankDto> = listOf(tank)) : TanksApi {
        val requestedLocations = mutableListOf<String?>()
        var historyRequest: Triple<String, String, String>? = null
        var updateRequest: Pair<String, SaveTankDto>? = null

        override suspend fun getTanks(locationId: String?): Response<List<TankDto>> {
            requestedLocations += locationId
            return Response.success(inventory)
        }

        override suspend fun getTank(tankId: String) = Response.success(tank)

        override suspend fun getLevels(
            tankId: String,
            from: String,
            to: String,
        ): Response<List<TankLevelDto>> {
            historyRequest = Triple(tankId, from, to)
            return Response.success(emptyList())
        }

        override suspend fun createTank(request: SaveTankDto) = Response.success(tank)

        override suspend fun updateTank(tankId: String, request: SaveTankDto): Response<TankDto> {
            updateRequest = tankId to request
            return Response.success(tank.copy(capacityLiters = request.capacityLiters))
        }
    }

    private companion object {
        val tank = TankDto(
            id = "tank",
            name = "Main tank",
            locationId = "location",
            locationName = "Home",
            capacityLiters = BigDecimal("1000"),
            criticalLevelPercentage = BigDecimal("20"),
            deviceId = "sensor",
            status = "NO_DATA",
            currentLevelPercentage = null,
            availableLiters = null,
            lastReadingAt = null,
            prediction = null,
        )
    }
}
