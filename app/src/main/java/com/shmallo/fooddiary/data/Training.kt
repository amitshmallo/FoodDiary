package com.shmallo.fooddiary.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** One workout. Calories come from her watch. */
@Entity(tableName = "trainings", indices = [Index("timestamp")])
data class Training(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    /** e.g. "Running", "Strength" or anything she types */
    val type: String,
    val durationMin: Int? = null,
    val caloriesBurned: Double? = null,
    /** File name inside filesDir/photos, optional */
    val photoPath: String? = null,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    val dateTime: LocalDateTime
        get() = LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneId.systemDefault())
    val date: LocalDate get() = dateTime.toLocalDate()
    val emoji: String get() = TrainingTypes.emojiFor(type)
}

object TrainingTypes {
    val all = listOf(
        "Running" to "🏃",
        "Walking" to "🚶",
        "Strength" to "🏋️",
        "Cycling" to "🚴",
        "Swimming" to "🏊",
        "Pilates" to "🧘",
        "Yoga" to "🕉️",
        "HIIT" to "⚡",
        "Dance" to "💃",
        "Tennis" to "🎾",
        "Hiking" to "🥾",
    )

    fun emojiFor(type: String): String =
        all.firstOrNull { it.first.equals(type.trim(), ignoreCase = true) }?.second ?: "💪"
}

@Dao
interface TrainingDao {
    @Query("SELECT * FROM trainings ORDER BY timestamp")
    fun allFlow(): Flow<List<Training>>

    @Query("SELECT * FROM trainings ORDER BY timestamp")
    suspend fun all(): List<Training>

    @Query("SELECT * FROM trainings WHERE id = :id")
    suspend fun get(id: Long): Training?

    @Insert
    suspend fun insert(t: Training): Long

    @Insert
    suspend fun insertAll(list: List<Training>)

    @Update
    suspend fun update(t: Training)

    @Delete
    suspend fun delete(t: Training)

    @Query("DELETE FROM trainings")
    suspend fun deleteAll()
}
