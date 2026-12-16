package io.github.autostoryposter.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.autostoryposter.data.model.RunResult
import io.github.autostoryposter.data.model.Target

@Entity(tableName = "videos")
data class VideoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** File name inside filesDir/videos. */
    val fileName: String,
    val displayName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val addedAt: Long,
)

@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val hour: Int,
    val minute: Int,
    /** Bit 0 = Monday … bit 6 = Sunday. See DaysOfWeek. */
    val daysOfWeekMask: Int,
    val enabled: Boolean,
    val targets: Set<Target>,
)

@Entity(
    tableName = "schedule_videos",
    primaryKeys = ["scheduleId", "videoId"],
    foreignKeys = [
        ForeignKey(
            entity = ScheduleEntity::class,
            parentColumns = ["id"],
            childColumns = ["scheduleId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = VideoEntity::class,
            parentColumns = ["id"],
            childColumns = ["videoId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("videoId")],
)
data class ScheduleVideoEntity(
    val scheduleId: Long,
    val videoId: Long,
    val orderIndex: Int,
)

@Entity(tableName = "run_logs", indices = [Index("startedAt")])
data class RunLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scheduleId: Long?,
    val startedAt: Long,
    val finishedAt: Long,
    val target: Target,
    val videoCount: Int,
    val result: RunResult,
    val message: String?,
)
