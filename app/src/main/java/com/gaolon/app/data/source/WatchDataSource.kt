package com.gaolon.app.data.source

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*

enum class MetricType(val label: String, val unit: String) { HR("HR", "bpm"), SPO2("SpO2", "%"), STRESS("Stres", "/100") }
enum class WatchConnectionState { DISCONNECTED, SIMULATED, CONNECTED }
data class SyncPayload(val rawSteps: List<Int>)
data class WatchHealthSettings(val autoHr: Boolean, val autoSpo2: Boolean, val intervalMin: Int)
data class WatchDeviceSettings(val raiseToWake: Boolean, val screenSeconds: Int)
data class WatchNotificationSettings(val calls: Boolean, val sms: Boolean)
sealed interface MeasurementState {
    data object Measuring : MeasurementState
    data class Done(val value: Int) : MeasurementState
}

interface WatchDataSource {
    val connectionState: StateFlow<WatchConnectionState>
    val batteryLevel: StateFlow<Int?>
    suspend fun syncHistory(sinceEpochMs: Long): Result<SyncPayload>
    fun measureNow(type: MetricType): Flow<MeasurementState>
    suspend fun updateHealthSettings(settings: WatchHealthSettings): Result<Unit>
    suspend fun updateDeviceSettings(settings: WatchDeviceSettings): Result<Unit>
    suspend fun updateNotificationSettings(settings: WatchNotificationSettings): Result<Unit>
    suspend fun findWatch(): Result<Unit>
    suspend fun disconnect(): Result<Unit>
}

class MockWatchSource : WatchDataSource {
    override val connectionState = MutableStateFlow(WatchConnectionState.SIMULATED)
    override val batteryLevel = MutableStateFlow<Int?>(85)
    override suspend fun syncHistory(sinceEpochMs: Long): Result<SyncPayload> {
        delay(1500)
        return Result.success(SyncPayload(List(12) { (40..100).random() }))
    }
    override fun measureNow(type: MetricType) = flow {
        emit(MeasurementState.Measuring)
        delay(3000)
        emit(MeasurementState.Done(when (type) {
            MetricType.HR -> (62..90).random()
            MetricType.SPO2 -> (94..99).random()
            MetricType.STRESS -> (15..70).random()
        }))
    }
    override suspend fun updateHealthSettings(settings: WatchHealthSettings) = Result.success(Unit)
    override suspend fun updateDeviceSettings(settings: WatchDeviceSettings) = Result.success(Unit)
    override suspend fun updateNotificationSettings(settings: WatchNotificationSettings) = Result.success(Unit)
    override suspend fun findWatch() = Result.success(Unit)
    override suspend fun disconnect() = Result.success(Unit)
}

class BleHuafitSource : WatchDataSource {
    // TODO: petakan UUID & byte protokol GloryFit dari hasil BLE Debug Console.
    private fun <T> todo(): Result<T> =
        Result.failure(NotImplementedError("Menunggu pemetaan UUID & byte protokol GloryFit"))
    override val connectionState = MutableStateFlow(WatchConnectionState.DISCONNECTED)
    override val batteryLevel = MutableStateFlow<Int?>(null)
    override suspend fun syncHistory(sinceEpochMs: Long) = todo<SyncPayload>()
    override fun measureNow(type: MetricType): Flow<MeasurementState> = emptyFlow()
    override suspend fun updateHealthSettings(settings: WatchHealthSettings) = todo<Unit>()
    override suspend fun updateDeviceSettings(settings: WatchDeviceSettings) = todo<Unit>()
    override suspend fun updateNotificationSettings(settings: WatchNotificationSettings) = todo<Unit>()
    override suspend fun findWatch() = todo<Unit>()
    override suspend fun disconnect() = todo<Unit>()
}
