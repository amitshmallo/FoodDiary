package com.shmallo.fooddiary.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** One eating "event" on the calendar. */
@Entity(tableName = "meals", indices = [Index("timestamp")])
data class Meal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** When it was (or will be) eaten, epoch millis. */
    val timestamp: Long,
    /** Her own words: what it was, how much she ate, etc. */
    val description: String = "",
    /** Total weight eaten, grams. */
    val weightGrams: Double? = null,
    /** File name inside filesDir/photos (relative, so backups restore cleanly). */
    val photoPath: String? = null,
    /** Short dish name (from AI or typed). */
    val name: String? = null,
    val calories: Double? = null,
    val protein: Double? = null,
    val carbs: Double? = null,
    val fat: Double? = null,
    /** A future/planned meal: shown on the calendar but not counted until eaten. */
    val planned: Boolean = false,
    val aiState: String = AiState.NONE,
    val aiNote: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val dateTime: LocalDateTime
        get() = LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneId.systemDefault())
    val date: LocalDate get() = dateTime.toLocalDate()
    val title: String
        get() = name?.takeIf { it.isNotBlank() }
            ?: description.lineSequence().firstOrNull()?.takeIf { it.isNotBlank() }?.take(60)
            ?: "Meal"
}

object AiState {
    const val NONE = "none"
    const val PENDING = "pending"
    const val DONE = "done"
    const val ERROR = "error"
}
