package com.example.petdiary.ui

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File

object PdfExport {
    /** Рисует текст отчёта на страницах A4 и возвращает uri для отправки. */
    fun create(c: Context, name: String, text: String): android.net.Uri {
        val doc = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f }
        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNo).create())
        var y = 50f
        for (raw in text.lines()) {
            var line = raw
            do {
                val n = paint.breakText(line, true, 495f, null).coerceAtLeast(1)
                if (y > 800f) {
                    doc.finishPage(page); pageNo++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNo).create()); y = 50f
                }
                page.canvas.drawText(line.substring(0, minOf(n, line.length)), 50f, y, paint)
                y += 18f
                line = line.drop(n)
            } while (line.isNotEmpty())
        }
        doc.finishPage(page)
        val dir = File(c.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "$name.pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return FileProvider.getUriForFile(c, "${c.packageName}.files", file)
    }
}
