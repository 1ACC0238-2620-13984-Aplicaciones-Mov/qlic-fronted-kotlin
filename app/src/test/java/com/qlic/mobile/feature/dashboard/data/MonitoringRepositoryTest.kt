package com.qlic.mobile.feature.dashboard.data

import com.qlic.mobile.core.network.ApiResult
import com.qlic.mobile.core.network.SessionSnapshot
import com.qlic.mobile.feature.auth.domain.AuthSession
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import okhttp3.Headers
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class MonitoringRepositoryTest {
    @Test
    fun `history requests the selected location and sums only days with readings`() = runBlocking {
        val api = FakeMonitoringApi().apply {
            readings = listOf(
                MonitoringReading("2026-11-25T11:05:00", 2.5),
                MonitoringReading("2026-11-23T14:02:00", 10.25),
                MonitoringReading("2026-11-23T12:52:00", 0.75),
            )
        }
        val from = LocalDate.of(2026, 11, 19)
        val to = LocalDate.of(2026, 11, 25)

        val result = repository(api).getConsumptionHistory(from, to, "location-a")

        assertEquals(Triple("2026-11-19", "2026-11-25", "location-a"), api.requestedHistory)
        assertEquals(
            ApiResult.Success(
                ConsumptionHistory(
                    from,
                    to,
                    listOf(DailyConsumption(LocalDate.of(2026, 11, 23), 11.0), DailyConsumption(to, 2.5)),
                ),
            ),
            result,
        )
    }

    @Test
    fun `unchanged dashboard uses the cached copy as current`() = runBlocking {
        val api = FakeMonitoringApi()
        val repository = repository(api)
        val original = (repository.getDashboard("location-a") as ApiResult.Success).value
        api.dashboard = { notModified() }

        val current = (repository.getDashboard("location-a") as ApiResult.Success).value

        assertEquals("\"dashboard-v1\"", api.requestedETag)
        assertEquals(original.dashboard, current.dashboard)
        assertFalse(current.isOffline)
    }

    @Test
    fun `offline copy only serves the active session and exact location`() = runBlocking {
        val api = FakeMonitoringApi()
        val session = authenticatedSnapshot()
        val repository = repository(api, session)
        repository.getDashboard("location-a")
        api.dashboard = { throw IOException("Offline") }

        val cached = (repository.getDashboard("location-a") as ApiResult.Success).value

        assertTrue(cached.isOffline)
        assertEquals(ApiResult.NetworkError, repository.getDashboard("location-b"))
        session.updateSession(AuthSession("token-a", "account-a"))
        assertEquals(ApiResult.NetworkError, repository.getDashboard("location-a"))
    }

    @Test
    fun `forbidden response cannot expose dashboard cache`() = runBlocking {
        val api = FakeMonitoringApi()
        val repository = repository(api)
        repository.getDashboard(null)
        api.dashboard = { Response.error(403, "".toResponseBody()) }

        val result = repository.getDashboard(null)

        assertEquals(403, (result as ApiResult.Failure).statusCode)
    }

    @Test
    fun `missing copy after 304 requests the full dashboard once`() = runBlocking {
        val api = FakeMonitoringApi()
        val original = api.dashboard
        var calls = 0
        api.dashboard = { locationId ->
            if (++calls == 1) notModified() else original(locationId)
        }

        val result = repository(api).getDashboard(null)

        assertEquals(2, calls)
        assertEquals(null, api.requestedETag)
        assertTrue(result is ApiResult.Success)
    }

    private fun notModified(): Response<MonitoringDashboard> = Response.error(
        "".toResponseBody(),
        okhttp3.Response.Builder()
            .request(Request.Builder().url("https://example.com/api/v1/monitoring/dashboard").build())
            .protocol(Protocol.HTTP_1_1)
            .code(304)
            .message("Not Modified")
            .build(),
    )

    private fun repository(
        api: MonitoringApi,
        session: SessionSnapshot = authenticatedSnapshot(),
    ) = MonitoringRepository(api, session, object : MonitoringCache {
        private val snapshots = mutableMapOf<String, CachedDashboard>()
        override fun get(key: String): CachedDashboard? = snapshots[key]
        override fun put(key: String, snapshot: CachedDashboard) {
            snapshots[key] = snapshot
        }
        override fun clear() = snapshots.clear()
    })

    private fun authenticatedSnapshot() = SessionSnapshot().apply {
        updateSession(AuthSession("token-a", "account-a"))
    }

    private class FakeMonitoringApi : MonitoringApi {
        var requestedETag: String? = null
        var requestedHistory: Triple<String, String, String?>? = null
        var readings = emptyList<MonitoringReading>()
        var dashboard: (String?) -> Response<MonitoringDashboard> = { locationId ->
            Response.success(
                MonitoringDashboard(
                    locationId = locationId,
                    generatedAt = "2026-11-25T12:00:00",
                    lastReadingAt = null,
                    todayLiters = 0.0,
                    monthLiters = 0.0,
                    currentFlowLitersPerMinute = 0.0,
                    averagePressureBar = null,
                    devices = MonitoringDeviceSummary(0, 0, 0, 0, 0),
                    waterPoints = emptyList(),
                ),
                Headers.headersOf("ETag", "\"dashboard-v1\""),
            )
        }

        override suspend fun getDashboard(locationId: String?, ifNoneMatch: String?): Response<MonitoringDashboard> {
            requestedETag = ifNoneMatch
            return dashboard(locationId)
        }

        override suspend fun getLocations(): Response<List<MonitoringLocation>> = Response.success(emptyList())

        override suspend fun getConsumptionReadings(
            from: String,
            to: String,
            locationId: String?,
        ): Response<List<MonitoringReading>> {
            requestedHistory = Triple(from, to, locationId)
            return Response.success(readings)
        }

        override suspend fun getWaterPoints(locationId: String?): Response<List<MonitoringWaterPoint>> =
            Response.success(emptyList())

        override suspend fun createLocation(body: CreateLocation): Response<MonitoringLocation> =
            error("Unexpected creation")

        override suspend fun createWaterPoint(body: CreateWaterPoint): Response<MonitoringWaterPoint> =
            error("Unexpected creation")
    }
}
