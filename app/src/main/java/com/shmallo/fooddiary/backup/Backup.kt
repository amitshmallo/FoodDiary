package com.shmallo.fooddiary.backup

import android.content.Context
import android.net.Uri
import com.shmallo.fooddiary.Graph
import com.shmallo.fooddiary.data.Meal
import com.shmallo.fooddiary.data.MenuItem
import com.shmallo.fooddiary.data.Training
import com.shmallo.fooddiary.data.WeightEntry
import com.shmallo.fooddiary.util.Photos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Whole-diary backup as one .zip: meals.json (meals, weights, trainings, menu) + photos/. */
object Backup {
    suspend fun export(ctx: Context, uri: Uri): Int = withContext(Dispatchers.IO) {
        val meals = Graph.db.meals().all()
        val arr = JSONArray()
        meals.forEach { arr.put(toJson(it)) }
        val weights = JSONArray()
        Graph.db.weights().all().forEach {
            weights.put(JSONObject().put("epochDay", it.epochDay).put("kg", it.kg).putOpt("note", it.note))
        }
        val trainings = Graph.db.trainings().all()
        val tArr = JSONArray()
        trainings.forEach { tArr.put(trainingJson(it)) }
        val menu = Graph.db.menu().all()
        val mArr = JSONArray()
        menu.forEach { mArr.put(menuJson(it)) }
        val root = JSONObject().put("version", 4).put("meals", arr).put("weights", weights).put("trainings", tArr)
            .put("menu", mArr)
            .put("goalWeightKg", Graph.settings.value.goalWeightKg)
        ctx.contentResolver.openOutputStream(uri)?.use { os ->
            ZipOutputStream(os).use { zip ->
                zip.putNextEntry(ZipEntry("meals.json"))
                zip.write(root.toString().toByteArray())
                zip.closeEntry()
                (meals.mapNotNull { it.photoPath } + trainings.mapNotNull { it.photoPath } + menu.mapNotNull { it.photoPath }).distinct().filter(Photos::isSafeName).forEach { name ->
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
                            if (Photos.isStoredName(name)) File(tmp, name).outputStream().use { zip.copyTo(it) }
                        }
                    }
                }
            }
        } ?: error("Could not open file")
        val root = JSONObject(json ?: error("Not a Food Diary backup"))
        val arr = root.getJSONArray("meals")
        val meals = (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
        val wArr = root.optJSONArray("weights") ?: JSONArray() // v1 backups have none
        val weights = (0 until wArr.length()).map {
            val o = wArr.getJSONObject(it)
            WeightEntry(o.getLong("epochDay"), o.getDouble("kg"), if (o.isNull("note")) null else o.optString("note"))
        }

        val tIn = root.optJSONArray("trainings") ?: JSONArray() // v1/v2 backups have none
        val trainings = (0 until tIn.length()).map { trainingFrom(tIn.getJSONObject(it)) }

        val menuIn = root.optJSONArray("menu") // older backups have none: keep her current menu then
        val menu = menuIn?.let { a -> (0 until a.length()).map { menuFrom(a.getJSONObject(it)) } }

        // an older backup has no menu: she keeps her current menu, so keep its photos too
        if (menu == null) {
            Graph.db.menu().all().mapNotNull { it.photoPath }.filter(Photos::isStoredName).forEach { name ->
                Photos.file(ctx, name).takeIf { it.exists() }?.let { f -> f.renameTo(File(tmp, name)) }
            }
        }
        val dao = Graph.db.meals()
        dao.deleteAll()
        Photos.dir(ctx).listFiles()?.forEach { it.delete() }
        tmp.listFiles()?.forEach { it.renameTo(Photos.file(ctx, it.name)) }
        dao.insertAll(meals)
        Graph.db.weights().deleteAll()
        Graph.db.weights().insertAll(weights)
        Graph.db.trainings().deleteAll()
        Graph.db.trainings().insertAll(trainings)
        if (menu != null) {
            Graph.db.menu().deleteAll()
            Graph.db.menu().insertAll(menu)
        }
        if (root.has("goalWeightKg")) Graph.settings.update { it.copy(goalWeightKg = root.getDouble("goalWeightKg")) }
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
            weightGrams = d("weightGrams"), photoPath = s("photoPath")?.takeIf(Photos::isStoredName), name = s("name"),
            calories = d("calories"), protein = d("protein"), carbs = d("carbs"), fat = d("fat"),
            planned = o.optBoolean("planned"), aiState = o.optString("aiState", "none"), aiNote = s("aiNote"),
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
        )
    }

    private fun trainingJson(t: Training) = JSONObject().apply {
        put("id", t.id); put("timestamp", t.timestamp); put("type", t.type)
        putOpt("durationMin", t.durationMin); putOpt("caloriesBurned", t.caloriesBurned)
        putOpt("photoPath", t.photoPath); put("note", t.note); put("createdAt", t.createdAt)
    }

    private fun trainingFrom(o: JSONObject) = Training(
        id = o.optLong("id"), timestamp = o.getLong("timestamp"), type = o.optString("type", "Workout"),
        durationMin = if (o.isNull("durationMin") || !o.has("durationMin")) null else o.getInt("durationMin"),
        caloriesBurned = if (o.isNull("caloriesBurned") || !o.has("caloriesBurned")) null else o.getDouble("caloriesBurned"),
        photoPath = if (o.isNull("photoPath") || !o.has("photoPath")) null else o.getString("photoPath").takeIf(Photos::isStoredName),
        note = o.optString("note"), createdAt = o.optLong("createdAt", System.currentTimeMillis()),
    )

    private fun menuJson(m: MenuItem) = JSONObject().apply {
        put("id", m.id); put("name", m.name); put("description", m.description)
        putOpt("weightGrams", m.weightGrams); put("calories", m.calories)
        putOpt("protein", m.protein); putOpt("carbs", m.carbs); putOpt("fat", m.fat); put("createdAt", m.createdAt)
        putOpt("photoPath", m.photoPath)
    }

    private fun menuFrom(o: JSONObject): MenuItem {
        fun d(k: String) = if (o.has(k) && !o.isNull(k)) o.getDouble(k) else null
        return MenuItem(
            id = o.optLong("id"), name = o.optString("name").take(80), description = o.optString("description"),
            weightGrams = d("weightGrams"), calories = d("calories") ?: 0.0,
            protein = d("protein"), carbs = d("carbs"), fat = d("fat"),
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            photoPath = if (o.isNull("photoPath") || !o.has("photoPath")) null else o.getString("photoPath").takeIf(Photos::isStoredName),
        )
    }
}
