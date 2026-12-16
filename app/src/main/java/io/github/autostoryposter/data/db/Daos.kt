package io.github.autostoryposter.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDao {
    @Query("SELECT * FROM videos ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<VideoEntity>>

    @Insert
    suspend fun insert(video: VideoEntity): Long

    @Delete
    suspend fun delete(video: VideoEntity)

    @Query("UPDATE videos SET displayName = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("SELECT * FROM videos WHERE id = :id")
    suspend fun get(id: Long): VideoEntity?
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY id")
    fun observeAll(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules ORDER BY id")
    suspend fun getAll(): List<ScheduleEntity>

    @Query("SELECT * FROM schedules WHERE id = :id")
    suspend fun get(id: Long): ScheduleEntity?

    @Upsert
    suspend fun upsert(schedule: ScheduleEntity): Long

    @Query("UPDATE schedules SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Insert
    suspend fun insertVideos(rows: List<ScheduleVideoEntity>)

    @Query("DELETE FROM schedule_videos WHERE scheduleId = :scheduleId")
    suspend fun clearVideos(scheduleId: Long)

    @Transaction
    suspend fun replaceVideos(scheduleId: Long, videoIds: List<Long>) {
        clearVideos(scheduleId)
        insertVideos(videoIds.mapIndexed { i, id -> ScheduleVideoEntity(scheduleId, id, i) })
    }

    @Query(
        "SELECT v.* FROM videos v INNER JOIN schedule_videos sv ON sv.videoId = v.id " +
            "WHERE sv.scheduleId = :scheduleId ORDER BY sv.orderIndex"
    )
    suspend fun videosFor(scheduleId: Long): List<VideoEntity>

    @Query(
        "SELECT v.* FROM videos v INNER JOIN schedule_videos sv ON sv.videoId = v.id " +
            "WHERE sv.scheduleId = :scheduleId ORDER BY sv.orderIndex"
    )
    fun observeVideosFor(scheduleId: Long): Flow<List<VideoEntity>>
}

@Dao
interface RunLogDao {
    @Insert
    suspend fun insert(log: RunLogEntity): Long

    @Query("SELECT * FROM run_logs ORDER BY startedAt DESC, id DESC LIMIT 500")
    fun observeRecent(): Flow<List<RunLogEntity>>

    @Query("SELECT * FROM run_logs WHERE startedAt >= :since ORDER BY startedAt DESC, id DESC")
    fun observeSince(since: Long): Flow<List<RunLogEntity>>

    @Query("DELETE FROM run_logs WHERE startedAt < :before")
    suspend fun deleteOlderThan(before: Long)
}
