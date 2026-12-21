package com.gaolon.app.data.local
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity data class Sample(val type: String, val time: Long, val value: Int, @PrimaryKey(autoGenerate = true) val id: Long = 0)
@Entity data class StepBucket(val time: Long, val rawSteps: Int, @PrimaryKey(autoGenerate = true) val id: Long = 0)
@Entity data class SleepSegment(val start: Long, val minutes: Int, val stage: String, val isNap: Boolean, @PrimaryKey(autoGenerate = true) val id: Long = 0)
@Entity data class Workout(val type: String, val start: Long, val durationSec: Int, @PrimaryKey(autoGenerate = true) val id: Long = 0)
@Entity data class Moment(val time: Long, val note: String, @PrimaryKey(autoGenerate = true) val id: Long = 0)

@Dao interface GaolonDao {
    @Insert suspend fun samples(x: List<Sample>)
    @Insert suspend fun steps(x: List<StepBucket>)
    @Insert suspend fun sleep(x: List<SleepSegment>)
    @Insert suspend fun workouts(x: List<Workout>)
    @Query("SELECT * FROM Workout ORDER BY start DESC") fun workoutList(): Flow<List<Workout>>
    @Query("SELECT * FROM Moment ORDER BY time DESC") fun momentList(): Flow<List<Moment>>
    @Insert suspend fun moment(x: Moment)
    @Query("SELECT COUNT(*) FROM StepBucket") suspend fun count(): Int
    @Query("SELECT * FROM StepBucket WHERE time >= :since") fun stepsSince(since: Long): Flow<List<StepBucket>>
    @Query("SELECT * FROM Sample WHERE time >= :since ORDER BY time") fun samplesSince(since: Long): Flow<List<Sample>>
    @Query("SELECT * FROM SleepSegment WHERE start >= :since") fun sleepSince(since: Long): Flow<List<SleepSegment>>
}

@Database(entities = [Sample::class, StepBucket::class, SleepSegment::class, Workout::class, Moment::class], version = 1, exportSchema = false)
abstract class GaolonDb : RoomDatabase() { abstract fun dao(): GaolonDao }
