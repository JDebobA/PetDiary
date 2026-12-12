package com.example.petdiary.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.example.petdiary.R

/** Простой линейный график веса без внешних библиотек. */
class WeightChartView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private var values: List<Double> = emptyList()
    private var first = ""
    private var last = ""
    private var forecast: Double? = null
    private val dp = resources.displayMetrics.density
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.primary_brown); strokeWidth = 3 * dp; style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.accent_warm) }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_muted); textSize = 11 * dp
    }

    private val dash = Paint(line).apply { pathEffect = android.graphics.DashPathEffect(floatArrayOf(10 * dp, 8 * dp), 0f); alpha = 140 }
    private val dotFaded = Paint(dot).apply { alpha = 140 }

    fun setData(values: List<Double>, firstDate: String, lastDate: String, forecast: Double? = null) {
        this.forecast = forecast; this.values = values; first = firstDate; last = lastDate
        visibility = if (values.size >= 2) VISIBLE else GONE
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        if (values.size < 2) return
        val pad = 14 * dp
        val w = width - 2 * pad
        val h = height - 2 * pad - 14 * dp
        val all = values + listOfNotNull(forecast)
        val lo = all.min(); val hi = all.max()
        val span = if (hi - lo < 0.01) 1.0 else hi - lo
        fun x(i: Int) = pad + w * i / (all.size - 1)
        fun y(v: Double) = pad + (h * (1 - (v - lo) / span)).toFloat()
        for (i in 1 until values.size) c.drawLine(x(i - 1), y(values[i - 1]), x(i), y(values[i]), line)
        forecast?.let {
            c.drawLine(x(values.size - 1), y(values.last()), x(values.size), y(it), dash)
            c.drawCircle(x(values.size), y(it), 4.5f * dp, dotFaded)
        }
        values.forEachIndexed { i, v -> c.drawCircle(x(i), y(v), 4.5f * dp, dot) }
        c.drawText("$first · ${values.first()} кг", pad, height - 4 * dp, text)
        val r = if (forecast != null) "прогноз · ${"%.1f".format(forecast)} кг" else "$last · ${values.last()} кг"
        c.drawText(r, width - pad - text.measureText(r), height - 4 * dp, text)
    }
}
