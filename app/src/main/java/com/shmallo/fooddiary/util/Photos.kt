package com.shmallo.fooddiary.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.shmallo.fooddiary.Graph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.max

/** Photos live in app-private storage: filesDir/photos/<uuid>.jpg */
object Photos {
    private const val MAX_SIDE = 1600

    fun dir(ctx: Context): File = File(ctx.filesDir, "photos").apply { mkdirs() }

    /**
     * The file for a stored photo name. Rejects names that could point outside the photos folder
     * ("/", "\\", ".."), e.g. from a crafted backup, so nothing else in the app's storage can be read or deleted.
     */
    fun file(ctx: Context, name: String): File {
        require(isSafeName(name)) { "Invalid photo name" }
        return File(dir(ctx), name)
    }

    /** For showing or reading a photo: null instead of a crash if the stored name is unsafe. */
    fun fileOrNull(ctx: Context, name: String?): File? = name?.takeIf(::isSafeName)?.let { File(dir(ctx), it) }

    fun isSafeName(name: String): Boolean =
        name.isNotBlank() && '/' !in name && '\\' !in name && ".." !in name

    private val stored = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\.jpg$")

    /** True for names this app creates: "<uuid>.jpg". */
    fun isStoredName(name: String?): Boolean = name != null && stored.matches(name)

    /** A fresh content:// Uri the camera app can write to. */
    fun newCaptureUri(ctx: Context): Uri {
        val d = File(ctx.cacheDir, "capture").apply { mkdirs() }
        val f = File(d, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
    }

    /** Copy an image into app storage: upright, downscaled, JPEG. Returns the file name. */
    suspend fun import(ctx: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val cr = ctx.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val bmp = cr.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Could not read image")

        val orientation = runCatching {
            cr.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }
        }.getOrNull() ?: 1
        val rotation = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        val scale = MAX_SIDE.toFloat() / max(bmp.width, bmp.height)
        val m = Matrix().apply {
            if (scale < 1f) postScale(scale, scale)
            if (rotation != 0f) postRotate(rotation)
        }
        val out = if (m.isIdentity) bmp else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)

        val name = "${UUID.randomUUID()}.jpg"
        file(ctx, name).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        name
    }

    /**
     * A photo can be shown by several entries (a meal, its duplicate, a menu item), so this deletes the file
     * only when no meal, workout or menu item uses it any more. Call it after the database change.
     */
    fun release(ctx: Context, name: String?) {
        if (name == null || !isSafeName(name)) return
        val app = ctx.applicationContext
        Graph.appScope.launch(Dispatchers.IO) {
            if (Graph.db.menu().photoUses(name) == 0) file(app, name).delete()
        }
    }

    fun clearCaptureCache(ctx: Context) {
        File(ctx.cacheDir, "capture").listFiles()?.forEach { it.delete() }
    }
}
