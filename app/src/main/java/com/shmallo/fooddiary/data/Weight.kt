package com.shmallo.fooddiary.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** One weigh-in per day (re-weighing the same day replaces it). */
@Entity(tableName = "weights")
data class WeightEntry(
    @PrimaryKey val epochDay: Long,
    val kg: Double,
    val note: String? = null,
) {
    val date: LocalDate get() = LocalDate.ofEpochDay(epochDay)
}

@Dao
interface WeightDao {
    @Query("SELECT * FROM weights ORDER BY epochDay")
    fun allFlow(): Flow<List<WeightEntry>>

    @Query("SELECT * FROM weights ORDER BY epochDay")
    suspend fun all(): List<WeightEntry>

    @Upsert
    suspend fun upsert(entry: WeightEntry)

    @Query("DELETE FROM weights WHERE epochDay = :epochDay")
    suspend fun delete(epochDay: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<WeightEntry>)

    @Query("DELETE FROM weights")
    suspend fun deleteAll()
}
