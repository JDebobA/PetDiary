package com.example.petdiary.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import kotlin.math.max

/** Фото копируются во внутреннее хранилище (сжатые до ~1280 px), чтобы не зависеть от галереи. */
object Photos {
    fun import(c: Context, uri: Uri): String? = runCatching {
        val dir = File(c.filesDir, "photos").apply { mkdirs() }
        val raw = File(dir, "tmp.raw")
        c.contentResolver.openInputStream(uri)!!.use { i -> raw.outputStream().use { i.copyTo(it) } }
        var bmp = decode(raw.path, 1280)!!
        val deg = when (ExifInterface(raw.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (deg != 0f) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(deg) }, true)
        val out = File(dir, "${System.currentTimeMillis()}.jpg")
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        raw.delete()
        out.absolutePath
    }.getOrNull()

    fun delete(path: String) { runCatching { File(path).delete() } }

    private val cache = object : android.util.LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 8).toInt().coerceAtMost(24 * 1024 * 1024)
    ) { override fun sizeOf(key: String, value: Bitmap) = value.byteCount }
    private val io = java.util.concurrent.Executors.newSingleThreadExecutor()

    /** Показывает фото, не блокируя прокрутку: из кэша сразу, иначе декодирует в фоне. */
    fun show(view: android.widget.ImageView, path: String?, maxPx: Int) {
        view.tag = path
        if (path == null) { view.setImageDrawable(null); return }
        val key = "$path@$maxPx"
        cache.get(key)?.let { view.setImageBitmap(it); return }
        view.setImageDrawable(null)
        io.execute {
            val b = decode(path, maxPx, rgb565 = true) ?: return@execute
            cache.put(key, b)
            view.post { if (view.tag == path) view.setImageBitmap(b) }
        }
    }

    fun decode(path: String, maxPx: Int, rgb565: Boolean = false): Bitmap? = runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, o)
        o.inSampleSize = max(1, max(o.outWidth, o.outHeight) / maxPx)
        o.inJustDecodeBounds = false
        if (rgb565) o.inPreferredConfig = Bitmap.Config.RGB_565 // вдвое меньше памяти
        BitmapFactory.decodeFile(path, o)
    }.getOrNull()
}
