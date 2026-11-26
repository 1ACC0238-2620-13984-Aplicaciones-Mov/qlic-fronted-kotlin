package com.qlic.mobile.feature.dashboard.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.qlic.mobile.core.network.ApiResult
import com.qlic.mobile.core.network.SessionSnapshot
import com.qlic.mobile.core.network.apiCall
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalDateTime

data class DashboardSnapshot(val dashboard: MonitoringDashboard, val isOffline: Boolean = false)

data class DailyConsumption(val date: LocalDate, val liters: Double)

data class ConsumptionHistory(val from: LocalDate, val to: LocalDate, val days: List<DailyConsumption>)

class MonitoringRepository internal constructor(
    private val api: MonitoringApi,
    private val sessionSnapshot: SessionSnapshot,
    private val cache: MonitoringCache,
) {
    constructor(api: MonitoringApi, sessionSnapshot: SessionSnapshot, context: Context) :
        this(api, sessionSnapshot, PreferencesMonitoringCache(context))

    suspend fun getLocations(): ApiResult<List<MonitoringLocation>> = apiCall { api.getLocations() }

    suspend fun getWaterPoints(locationId: String? = null): ApiResult<List<MonitoringWaterPoint>> =
        apiCall { api.getWaterPoints(locationId) }

    suspend fun createLocation(name: String): ApiResult<MonitoringLocation> =
        apiCall { api.createLocation(CreateLocation(name)) }

    suspend fun createWaterPoint(locationId: String, name: String): ApiResult<MonitoringWaterPoint> =
        apiCall { api.createWaterPoint(CreateWaterPoint(locationId, name)) }

    suspend fun getConsumptionHistory(
        from: LocalDate,
        to: LocalDate,
        locationId: String?,
    ): ApiResult<ConsumptionHistory> {
        val session = sessionSnapshot.currentSession() ?: return ApiResult.Unauthorized
        val result = apiCall { api.getConsumptionReadings(from.toString(), to.toString(), locationId) }
        if (sessionSnapshot.currentSession()?.sessionId != session.sessionId) return ApiResult.Unauthorized

        return when (result) {
            is ApiResult.Success -> {
                val totals = sortedMapOf<LocalDate, Double>()
                for (reading in result.value) {
                    val liters = reading.volumeLiters?.takeIf { it.isFinite() && it >= 0 } ?: continue
                    val recordedAt = reading.recordedAt ?: continue
                    val date = runCatching { LocalDateTime.parse(recordedAt).toLocalDate() }.getOrNull() ?: continue
                    if (date in from..to) totals[date] = (totals[date] ?: 0.0) + liters
                }
                ApiResult.Success(ConsumptionHistory(from, to, totals.map { (date, liters) -> DailyConsumption(date, liters) }))
            }
            ApiResult.Empty -> ApiResult.Success(ConsumptionHistory(from, to, emptyList()))
            ApiResult.NetworkError -> ApiResult.NetworkError
            ApiResult.Unauthorized -> ApiResult.Unauthorized
            is ApiResult.Failure -> result
        }
    }

    suspend fun getDashboard(locationId: String?): ApiResult<DashboardSnapshot> {
        val session = sessionSnapshot.currentSession() ?: return ApiResult.Unauthorized
        val key = MessageDigest.getInstance("SHA-256")
            .digest("${session.accountId}:${session.sessionId}:${locationId.orEmpty()}".toByteArray())
            .joinToString("") { "%02x".format(it) }
        val stored = synchronized(cache) { cache.get(key) }
        var etag: String? = null

        suspend fun fetch(ifNoneMatch: String?): ApiResult<MonitoringDashboard> = apiCall {
            api.getDashboard(locationId, ifNoneMatch).also { etag = it.headers()["ETag"] }
        }
        var result = fetch(stored?.etag)
        if (result is ApiResult.Failure && result.statusCode == 304 && stored == null) {
            result = fetch(null)
        }

        return synchronized(cache) {
            if (sessionSnapshot.currentSession()?.sessionId != session.sessionId) {
                return@synchronized ApiResult.Unauthorized
            }
            when (val response = result) {
                is ApiResult.Success -> {
                    if (response.value.locationId != locationId) {
                        ApiResult.Failure()
                    } else {
                        cache.put(key, CachedDashboard(etag, response.value))
                        ApiResult.Success(DashboardSnapshot(response.value))
                    }
                }
                ApiResult.NetworkError ->
                    stored?.let { ApiResult.Success(DashboardSnapshot(it.dashboard, isOffline = true)) }
                        ?: ApiResult.NetworkError
                is ApiResult.Failure -> when {
                    response.statusCode == 304 && stored != null ->
                        ApiResult.Success(DashboardSnapshot(stored.dashboard))
                    response.statusCode in setOf(502, 503, 504) && stored != null ->
                        ApiResult.Success(DashboardSnapshot(stored.dashboard, isOffline = true))
                    else -> response
                }
                ApiResult.Unauthorized -> ApiResult.Unauthorized
                ApiResult.Empty -> ApiResult.Empty
            }
        }
    }

    fun clearCache() = synchronized(cache) { cache.clear() }
}

internal data class CachedDashboard(
    @SerializedName("etag") val etag: String?,
    @SerializedName("dashboard") val dashboard: MonitoringDashboard,
)

internal interface MonitoringCache {
    fun get(key: String): CachedDashboard?
    fun put(key: String, snapshot: CachedDashboard)
    fun clear()
}

private class PreferencesMonitoringCache(context: Context) : MonitoringCache {
    private val preferences = context.getSharedPreferences("monitoring_dashboard", Context.MODE_PRIVATE)
    private val gson = Gson()

    override fun get(key: String): CachedDashboard? = preferences.getString(key, null)?.let { value ->
        runCatching { gson.fromJson(value, CachedDashboard::class.java) }.getOrNull()
    }

    override fun put(key: String, snapshot: CachedDashboard) {
        preferences.edit().putString(key, gson.toJson(snapshot)).apply()
    }

    override fun clear() {
        preferences.edit().clear().apply()
    }
}
