package com.shmallo.fooddiary.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MealDao {
    @Query("SELECT * FROM meals WHERE timestamp >= :start AND timestamp < :end ORDER BY timestamp")
    fun between(start: Long, end: Long): Flow<List<Meal>>

    @Query("SELECT * FROM meals WHERE photoPath IS NOT NULL ORDER BY timestamp DESC")
    fun withPhotos(): Flow<List<Meal>>

    @Query("SELECT * FROM meals ORDER BY timestamp")
    fun allFlow(): Flow<List<Meal>>

    @Query("SELECT * FROM meals ORDER BY timestamp")
    suspend fun all(): List<Meal>

    @Query("SELECT * FROM meals WHERE id = :id")
    suspend fun get(id: Long): Meal?

    @Insert
    suspend fun insert(meal: Meal): Long

    @Insert
    suspend fun insertAll(meals: List<Meal>)

    @Update
    suspend fun update(meal: Meal)

    @Delete
    suspend fun delete(meal: Meal)

    @Query("DELETE FROM meals")
    suspend fun deleteAll()
}

/**
 * IMPORTANT for updates: if you change [Meal], bump `version` and add a Migration.
 * Never use fallbackToDestructiveMigration, it would wipe her diary.
 */
@Database(entities = [Meal::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun meals(): MealDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "food_diary.db").build()
    }
}
