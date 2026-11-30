package com.qlic.mobile.feature.devices.domain

import com.qlic.mobile.core.network.ApiResult

interface DeviceRepository {
    suspend fun getDevices(locationId: String? = null): ApiResult<List<Device>>

    suspend fun registerDevice(input: RegisterDeviceInput): ApiResult<Device>

    suspend fun assignWaterPoint(deviceId: String, waterPointId: String): ApiResult<Device>

    suspend fun renameDevice(deviceId: String, name: String?, waterPointId: String?): ApiResult<Device>

    suspend fun deleteDevice(deviceId: String): ApiResult<Unit>
}
