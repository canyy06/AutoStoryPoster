package io.github.autostoryposter.data.db

import androidx.room.TypeConverter
import io.github.autostoryposter.data.model.RunResult
import io.github.autostoryposter.data.model.Target

class Converters {
    @TypeConverter
    fun fromTargets(targets: Set<Target>): String = targets.sortedBy { it.ordinal }.joinToString(",") { it.name }

    @TypeConverter
    fun toTargets(value: String): Set<Target> =
        value.split(",").mapNotNull { name -> Target.entries.firstOrNull { it.name == name.trim() } }.toSet()

    @TypeConverter
    fun fromTarget(target: Target): String = target.name

    @TypeConverter
    fun toTarget(value: String): Target = Target.valueOf(value)

    @TypeConverter
    fun fromResult(result: RunResult): String = result.name

    @TypeConverter
    fun toResult(value: String): RunResult = RunResult.valueOf(value)
}
