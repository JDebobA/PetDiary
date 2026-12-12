package com.example.petdiary

import com.example.petdiary.data.DiaryEntry
import com.example.petdiary.data.Insights
import com.example.petdiary.data.PetLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

class InsightsTest {
    private val start = PetLogic.parseDate("2026-01-01")!!.time

    private fun w(day: Int, kg: Double) = DiaryEntry(
        petId = 1, date = PetLogic.toIso(java.util.Date(start + day * 86_400_000L)), title = "w", description = "", weight = kg
    )

    @Test fun regressionRecoversLine() {
        val e = (0..9).map { w(it * 3, 4.0 + 0.02 * it * 3) }
        val f = Insights.forecast(e, 30)!!
        assertEquals(0.02 * 7, f.slopePerWeek, 1e-6)
        assertEquals(4.0 + 0.02 * (27 + 30), f.kg, 1e-6)
        assertTrue(f.r2 > 0.999)
    }

    @Test fun regressionBeatsNaiveBaselineOnNoisyTrend() {
        val series = (0..39).map { 5.0 + 0.015 * it + 0.08 * sin(it * 1.7) }
        var reg = 0.0; var naive = 0.0; var n = 0
        for (k in 10 until 40) {
            val train = series.take(k).mapIndexed { i, v -> w(i, v) }
            val p = Insights.forecast(train, 1)!!.kg
            reg += abs(series[k] - p); naive += abs(series[k] - series[k - 1]); n++
        }
        assertTrue("MAE регрессии ${reg / n} должна быть меньше наивной ${naive / n}", reg < naive)
    }

    @Test fun suddenDropIsFlagged() {
        val e = listOf(w(0, 5.0), w(7, 5.05), w(14, 5.0), w(21, 4.2))
        assertEquals(1, Insights.weightAnomalies(e).size)
        assertEquals(0, Insights.weightAnomalies(listOf(w(0, 5.0), w(7, 5.05), w(14, 5.0))).size)
    }

    @Test fun steadyLossRaisesAttention() {
        val now = java.util.Date(start + 60 * 86_400_000L)
        val e = (0..8).map { w(it * 7, 6.0 - 0.1 * it) }
        val n = Insights.notes(e, now)
        assertTrue(n.any { it.attention && it.text.startsWith("Вес снижается") })
    }

    @Test fun tooFewPointsGivesNoForecast() = assertEquals(null, Insights.forecast(listOf(w(0, 5.0), w(5, 5.1))))
}
