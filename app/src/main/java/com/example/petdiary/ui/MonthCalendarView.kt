package com.example.petdiary.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import com.example.petdiary.R
import com.example.petdiary.data.DiaryEntry
import com.example.petdiary.data.EventType
import java.util.Calendar
import java.util.Locale

/** Месячный календарь: у дня с записями точки цвета типа события; тап по дню вызывает onDay("дд.мм.гггг"). */
class MonthCalendarView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    var onDay: (String) -> Unit = {}
    private val month = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1) }
    private var dots: Map<String, List<Int>> = emptyMap()
    private val dp = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val head = 40 * dp

    fun setEntries(list: List<DiaryEntry>) {
        dots = list.groupBy { it.date }.mapValues { (_, es) ->
            es.map { e ->
                when (runCatching { EventType.valueOf(e.eventType) }.getOrDefault(EventType.OTHER)) {
                    EventType.FEEDING -> 0xFFF2994A.toInt()
                    EventType.WALK, EventType.TRAINING -> 0xFF27AE60.toInt()
                    EventType.MEDICINE, EventType.VACCINATION, EventType.PARASITES, EventType.ILLNESS -> 0xFF9B51E0.toInt()
                    EventType.CHECKUP, EventType.GROOMING, EventType.BATH -> 0xFF2D9CDB.toInt()
                    else -> Color.GRAY
                }
            }.distinct().take(3)
        }
        invalidate()
    }

    private fun offset() = (month[Calendar.DAY_OF_WEEK] + 5) % 7 // понедельник = 0

    override fun onDraw(c: Canvas) {
        val text = ContextCompat.getColor(context, R.color.text_main)
        val muted = ContextCompat.getColor(context, R.color.text_muted)
        p.textSize = 15 * dp; p.color = text
        val title = month.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale("ru")) + " " + month[Calendar.YEAR]
        c.drawText("◀   $title   ▶", width / 2f, 26 * dp, p)
        val cell = width / 7f
        val rowH = (height - head) / 6f
        p.textSize = 13 * dp
        val today = Calendar.getInstance()
        for (d in 1..month.getActualMaximum(Calendar.DAY_OF_MONTH)) {
            val idx = offset() + d - 1
            val cx = (idx % 7 + 0.5f) * cell
            val cy = head + (idx / 7) * rowH
            val isToday = today[Calendar.YEAR] == month[Calendar.YEAR] && today[Calendar.MONTH] == month[Calendar.MONTH] && today[Calendar.DAY_OF_MONTH] == d
            p.color = if (isToday) ContextCompat.getColor(context, R.color.primary_brown) else muted
            p.isFakeBoldText = isToday
            c.drawText(d.toString(), cx, cy + 15 * dp, p)
            p.isFakeBoldText = false
            val day = dots[key(d)]
            if (day != null) day.forEachIndexed { i, col ->
                p.color = col
                c.drawCircle(cx + (i - 0.5f * (day.size - 1)) * 8 * dp, cy + 24 * dp, 3 * dp, p)
            }
        }
    }

    private fun key(d: Int) = com.example.petdiary.data.PetLogic.toIso(month[Calendar.YEAR], month[Calendar.MONTH], d)

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_DOWN) return true
        if (e.action != MotionEvent.ACTION_UP) return false
        if (e.y < head) {
            month.add(Calendar.MONTH, if (e.x < width / 2f) -1 else 1); invalidate(); return true
        }
        val idx = ((e.y - head) / ((height - head) / 6f)).toInt() * 7 + (e.x / (width / 7f)).toInt()
        val d = idx - offset() + 1
        if (d in 1..month.getActualMaximum(Calendar.DAY_OF_MONTH)) onDay(key(d))
        return true
    }
}
