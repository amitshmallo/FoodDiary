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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
@Database(entities = [Meal::class, WeightEntry::class, Training::class, MenuItem::class], version = 5, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun meals(): MealDao
    abstract fun weights(): WeightDao
    abstract fun trainings(): TrainingDao
    abstract fun menu(): MenuDao

    companion object {
        /** 1.0.x -> 1.1.0: adds weight tracking. Existing meals are untouched. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `weights` (`epochDay` INTEGER NOT NULL, `kg` REAL NOT NULL, " +
                        "`note` TEXT, PRIMARY KEY(`epochDay`))",
                )
            }
        }

        /** 1.1.x -> 1.2.0: adds training tracking. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `trainings` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`timestamp` INTEGER NOT NULL, `type` TEXT NOT NULL, `durationMin` INTEGER, " +
                        "`caloriesBurned` REAL, `photoPath` TEXT, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_trainings_timestamp` ON `trainings` (`timestamp`)")
            }
        }

        /** 1.2.x -> 1.3.0: adds her saved menu. Only creates a new table; existing data is untouched. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `menu_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `description` TEXT NOT NULL, `weightGrams` REAL, `calories` REAL NOT NULL, " +
                        "`protein` REAL, `carbs` REAL, `fat` REAL, `createdAt` INTEGER NOT NULL)",
                )
            }
        }

        /** 1.3.0: menu items can keep a photo of the dish. Adds one nullable column; nothing else changes. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `menu_items` ADD COLUMN `photoPath` TEXT")
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "food_diary.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
    }
}
