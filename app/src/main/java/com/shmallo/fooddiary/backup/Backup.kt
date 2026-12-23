package com.shmallo.fooddiary.backup

import android.content.Context
import android.net.Uri
import com.shmallo.fooddiary.Graph
import com.shmallo.fooddiary.data.Meal
import com.shmallo.fooddiary.util.Photos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Whole-diary backup as one .zip: meals.json + photos/. */
object Backup {
    suspend fun export(ctx: Context, uri: Uri): Int = withContext(Dispatchers.IO) {
        val meals = Graph.db.meals().all()
        val arr = JSONArray()
        meals.forEach { arr.put(toJson(it)) }
        val root = JSONObject().put("version", 1).put("meals", arr)
        ctx.contentResolver.openOutputStream(uri)?.use { os ->
            ZipOutputStream(os).use { zip ->
                zip.putNextEntry(ZipEntry("meals.json"))
                zip.write(root.toString().toByteArray())
                zip.closeEntry()
                meals.mapNotNull { it.photoPath }.distinct().forEach { name ->
                    val f = Photos.file(ctx, name)
                    if (f.exists()) {
                        zip.putNextEntry(ZipEntry("photos/$name"))
                        f.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
        } ?: error("Could not open file")
        meals.size
    }

    /** Replaces everything with the backup's contents. */
    suspend fun import(ctx: Context, uri: Uri): Int = withContext(Dispatchers.IO) {
        var json: String? = null
        val tmp = File(ctx.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
        ctx.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    when {
                        e.name == "meals.json" -> json = zip.readBytes().decodeToString()
                        e.name.startsWith("photos/") && !e.isDirectory -> {
                            val name = File(e.name).name // strips any path tricks
                            File(tmp, name).outputStream().use { zip.copyTo(it) }
                        }
                    }
                }
            }
        } ?: error("Could not open file")
        val arr = JSONObject(json ?: error("Not a Food Diary backup")).getJSONArray("meals")
        val meals = (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }

        val dao = Graph.db.meals()
        dao.deleteAll()
        Photos.dir(ctx).listFiles()?.forEach { it.delete() }
        tmp.listFiles()?.forEach { it.renameTo(Photos.file(ctx, it.name)) }
        dao.insertAll(meals)
        tmp.deleteRecursively()
        meals.size
    }

    private fun toJson(m: Meal) = JSONObject().apply {
        put("id", m.id); put("timestamp", m.timestamp); put("description", m.description)
        putOpt("weightGrams", m.weightGrams); putOpt("photoPath", m.photoPath); putOpt("name", m.name)
        putOpt("calories", m.calories); putOpt("protein", m.protein); putOpt("carbs", m.carbs); putOpt("fat", m.fat)
        put("planned", m.planned); put("aiState", m.aiState); putOpt("aiNote", m.aiNote); put("createdAt", m.createdAt)
    }

    private fun fromJson(o: JSONObject): Meal {
        fun d(k: String) = if (o.has(k) && !o.isNull(k)) o.getDouble(k) else null
        fun s(k: String) = if (o.has(k) && !o.isNull(k)) o.getString(k) else null
        return Meal(
            id = o.optLong("id"), timestamp = o.getLong("timestamp"), description = o.optString("description"),
            weightGrams = d("weightGrams"), photoPath = s("photoPath"), name = s("name"),
            calories = d("calories"), protein = d("protein"), carbs = d("carbs"), fat = d("fat"),
            planned = o.optBoolean("planned"), aiState = o.optString("aiState", "none"), aiNote = s("aiNote"),
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
        )
    }
}
