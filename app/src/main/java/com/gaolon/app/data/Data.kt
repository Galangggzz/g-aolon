package com.gaolon.app.data
import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.room.withTransaction
import com.gaolon.app.data.local.*
import com.gaolon.app.data.source.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

private val Context.store by preferencesDataStore("settings")
data class Settings(val dark: Boolean = false, val height: Int = 180, val weight: Int = 70, val age: Int = 30,
    val stride: Double = 0.0, val target: Int = 8000, val order: String = "steps,sleep,hr,spo2,stress", val ble: Boolean = false)

private val DARK = booleanPreferencesKey("dark"); private val BLE = booleanPreferencesKey("ble")
private val H = intPreferencesKey("h"); private val W = intPreferencesKey("w"); private val A = intPreferencesKey("a")
private val S = doublePreferencesKey("stride"); private val T = intPreferencesKey("target"); private val O = stringPreferencesKey("order")

private fun millis(d: LocalDate, hour: Int) =
    d.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + hour * 3_600_000L

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val db = Room.databaseBuilder(app, GaolonDb::class.java, "gaolon.db").build()
    private val dao = db.dao()
    private val store = app.store
    val mock = MockWatchSource()
    val ble = BleHuafitSource()
    private val today = millis(LocalDate.now(), 0)
    val steps = dao.stepsSince(today)
    val samples = dao.samplesSince(today)
    val sleep = dao.sleepSince(today - 6 * 3_600_000L)
    val allSamples = dao.samplesSince(0)
    val allSteps = dao.stepsSince(0)
    val allSleep = dao.sleepSince(0)
    val settings = store.data.map {
        val d = Settings()
        Settings(it[DARK] ?: d.dark, it[H] ?: d.height, it[W] ?: d.weight, it[A] ?: d.age,
            it[S] ?: d.stride, it[T] ?: d.target, it[O] ?: d.order, it[BLE] ?: d.ble)
    }
    init { viewModelScope.launch { if (dao.count() == 0) seed() } }

    fun save(s: Settings) = viewModelScope.launch {
        store.edit { it[DARK] = s.dark; it[H] = s.height; it[W] = s.weight; it[A] = s.age
            it[S] = s.stride; it[T] = s.target; it[O] = s.order; it[BLE] = s.ble }
    }
    fun moment(note: String) = viewModelScope.launch { dao.moment(Moment(System.currentTimeMillis(), note)) }
    fun record(type: MetricType, value: Int) = viewModelScope.launch {
        dao.samples(listOf(Sample(type.name, System.currentTimeMillis(), value)))
    }
    suspend fun sync(source: WatchDataSource) = source.syncHistory(0).onSuccess { p ->
        dao.steps(p.rawSteps.map { StepBucket(System.currentTimeMillis(), it) })
    }
    fun regenerate() = viewModelScope.launch { withContext(Dispatchers.IO) { db.clearAllTables() }; seed() }

    // Data dummy 30 hari (MockWatchSource).
    private suspend fun seed() = db.withTransaction {
        val now = System.currentTimeMillis()
        for (n in 29 downTo 0) {
            val day = LocalDate.now().minusDays(n.toLong())
            dao.steps((7..21).map {
                StepBucket(millis(day, it), if (it % 3 == 0) (40..100).random() else (150..900).random())
            }.filter { it.time <= now })
            dao.samples((0..23).flatMap { h ->
                val t = millis(day, h)
                val asleep = h < 6
                listOf(
                    Sample("HR", t, if (asleep) (50..62).random() else (65..105).random()),
                    Sample("SPO2", t, if (asleep && (0..9).random() == 0) (91..94).random() else (95..99).random()),
                    Sample("STRESS", t, if (asleep) (5..30).random() else (20..85).random()))
            }.filter { it.time <= now })
            var t = millis(day, -1)
            val night = listOf("Ringan", "Nyenyak", "Ringan", "REM", "Terjaga", "Ringan", "Nyenyak", "REM").map { stage ->
                val m = if (stage == "Terjaga") (3..20).random() else (35..75).random()
                SleepSegment(t, m, stage, false).also { t += m * 60_000L }
            }
            val nap = if ((0..5).random() == 0) listOf(SleepSegment(millis(day, 13), (20..45).random(), "Ringan", true)) else emptyList()
            dao.sleep((night + nap).filter { it.start <= now })
            if (n % 4 == 1) dao.workouts(listOf(Workout("Jalan Kaki", millis(day, 17), (900..2700).random())))
        }
    }
}
