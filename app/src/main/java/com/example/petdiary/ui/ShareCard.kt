package com.example.petdiary.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import java.io.File

/** Рисует картинку-визитку питомца для отправки в соцсети. */
object ShareCard {
    fun create(c: Context, emoji: String, name: String, subtitle: String, badges: List<String>): android.net.Uri {
        val w = 1080; val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xFF1F6F66.toInt(), 0xFF0E3B36.toInt(), Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        p.color = 0x22FFFFFF; cv.drawCircle(w * 0.9f, h * 0.1f, 300f, p); cv.drawCircle(w * 0.05f, h * 0.95f, 240f, p)
        p.color = 0xFFFFC27A.toInt(); cv.drawCircle(w / 2f, 420f, 230f, p)
        p.textAlign = Paint.Align.CENTER
        p.textSize = 260f; p.color = 0xFF000000.toInt(); cv.drawText(emoji, w / 2f, 510f, p)
        p.color = 0xFFFFFFFF.toInt(); p.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); p.textSize = 110f
        cv.drawText(name.take(18), w / 2f, 800f, p)
        p.typeface = Typeface.DEFAULT; p.textSize = 48f; p.color = 0xCCFFFFFF.toInt()
        cv.drawText(subtitle.take(40), w / 2f, 880f, p)
        p.textSize = 56f; p.color = 0xFFFFFFFF.toInt()
        badges.take(4).forEachIndexed { i, b -> cv.drawText(b, w / 2f, 1010f + i * 80f, p) }
        p.textSize = 36f; p.color = 0x99FFFFFF.toInt()
        cv.drawText("PetDiary", w / 2f, 1290f, p)
        val dir = File(c.cacheDir, "reports").apply { mkdirs() }
        val f = File(dir, "pet_card.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return FileProvider.getUriForFile(c, "${c.packageName}.files", f)
    }
}
