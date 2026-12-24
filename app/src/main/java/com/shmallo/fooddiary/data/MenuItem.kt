package com.shmallo.fooddiary.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** A meal she eats often, saved to her menu. Nutrition is for [weightGrams] (if known). */
@Entity(tableName = "menu_items")
data class MenuItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val weightGrams: Double? = null,
    val calories: Double,
    val protein: Double? = null,
    val carbs: Double? = null,
    val fat: Double? = null,
    val createdAt: Long = System.currentTimeMillis(),
    /** the menu's own copy of a photo of the dish (photos/<uuid>.jpg), if she had one */
    val photoPath: String? = null,
)

@Dao
interface MenuDao {
    @Query("SELECT * FROM menu_items ORDER BY name COLLATE NOCASE")
    fun allFlow(): Flow<List<MenuItem>>

    @Query("SELECT * FROM menu_items ORDER BY name COLLATE NOCASE")
    suspend fun all(): List<MenuItem>

    @Query("SELECT * FROM menu_items WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun byName(name: String): MenuItem?

    @Insert
    suspend fun insert(item: MenuItem): Long

    @Insert
    suspend fun insertAll(items: List<MenuItem>)

    @Update
    suspend fun update(item: MenuItem)

    @Delete
    suspend fun delete(item: MenuItem)

    /** How many meals, workouts and menu items show this photo. Photos are shared, so delete one only at 0. */
    @Query(
        "SELECT (SELECT COUNT(*) FROM meals WHERE photoPath = :name) + " +
            "(SELECT COUNT(*) FROM trainings WHERE photoPath = :name) + " +
            "(SELECT COUNT(*) FROM menu_items WHERE photoPath = :name)",
    )
    suspend fun photoUses(name: String): Int

    @Query("DELETE FROM menu_items")
    suspend fun deleteAll()
}
