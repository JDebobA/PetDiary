package com.example.petdiary.data

import java.util.Date
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Самописная аналитика дневника без внешних библиотек и без отправки данных наружу:
 *  - линейная регрессия по методу наименьших квадратов (прогноз веса);
 *  - поиск аномалий по модифицированному z-score (медиана и MAD, устойчив к выбросам);
 *  - объяснимые правила оценки состояния: каждый вывод сопровождается причиной.
 * Это статистика, а не диагноз.
 */
object Insights {
    private const val DAY = 86_400_000.0

    data class Point(val day: Double, val kg: Double)
    data class Regression(val slopePerDay: Double, val intercept: Double, val r2: Double) {
        fun at(day: Double) = intercept + slopePerDay * day
    }
    data class Forecast(val kg: Double, val slopePerWeek: Double, val r2: Double)

    fun weightPoints(entries: List<DiaryEntry>): List<Point> = entries
        .mapNotNull { e -> val d = PetLogic.parseDate(e.date); val w = e.weight; if (d != null && w != null) Point(d.time / DAY, w) else null }
        .sortedBy { it.day }

    /** МНК: y = a + b·x. Нужны минимум 3 точки, разнесённые по времени. */
    fun fit(p: List<Point>): Regression? {
        if (p.size < 3) return null
        val mx = p.map { it.day }.average(); val my = p.map { it.kg }.average()
        val sxx = p.sumOf { (it.day - mx) * (it.day - mx) }
        if (sxx < 1e-9) return null
        val b = p.sumOf { (it.day - mx) * (it.kg - my) } / sxx
        val a = my - b * mx
        val ssTot = p.sumOf { (it.kg - my) * (it.kg - my) }
        val ssRes = p.sumOf { val e = it.kg - (a + b * it.day); e * e }
        return Regression(b, a, if (ssTot < 1e-12) 1.0 else 1 - ssRes / ssTot)
    }

    /** Прогноз веса через [daysAhead] дней от последнего измерения; null, если данных мало. */
    fun forecast(entries: List<DiaryEntry>, daysAhead: Int = 30): Forecast? {
        val p = weightPoints(entries)
        val r = fit(p) ?: return null
        return Forecast(r.at(p.last().day + daysAhead), r.slopePerDay * 7, r.r2)
    }

    /** Резкие скачки веса между соседними измерениями. */
    fun weightAnomalies(entries: List<DiaryEntry>): List<String> {
        val p = weightPoints(entries)
        val rel = p.zipWithNext().map { (a, b) -> (b.kg - a.kg) / a.kg }
        if (rel.isEmpty()) return emptyList()
        val med = median(rel)
        val mad = median(rel.map { abs(it - med) })
        return p.zipWithNext().mapIndexedNotNull { i, (a, b) ->
            val z = if (mad > 1e-9) 0.6745 * (rel[i] - med) / mad else 0.0
            val big = abs(rel[i]) >= 0.08 || (rel.size >= 5 && abs(z) > 3.5 && abs(rel[i]) >= 0.03)
            if (big) "Вес изменился на ${"%+.0f".format(rel[i] * 100)}% (${a.kg} → ${b.kg} кг) между измерениями" else null
        }
    }

    private fun median(v: List<Double>): Double {
        val s = v.sorted()
        return if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2
    }

    data class Note(val attention: Boolean, val text: String)

    fun notes(entries: List<DiaryEntry>, now: Date = Date()): List<Note> = buildList {
        val today = now.time / DAY
        fun type(e: DiaryEntry) = runCatching { EventType.valueOf(e.eventType) }.getOrDefault(EventType.OTHER)
        fun age(e: DiaryEntry) = PetLogic.parseDate(e.date)?.let { today - it.time / DAY }

        val p = weightPoints(entries)
        val r = fit(p.filter { today - it.day <= 90 })
        if (r != null && r.r2 >= 0.5) {
            val change = r.slopePerDay * 30 / p.last().kg
            if (change <= -0.05) add(Note(true, "Вес снижается: около ${"%.0f".format(-change * 100)}% в месяц"))
            else if (change >= 0.05) add(Note(true, "Вес растёт: около ${"%.0f".format(change * 100)}% в месяц"))
            else add(Note(false, "Вес стабилен"))
        }
        weightAnomalies(entries).lastOrNull()?.let { add(Note(true, it)) }

        val ill = entries.count { type(it) == EventType.ILLNESS && (age(it) ?: 999.0) <= 30 }
        if (ill >= 3) add(Note(true, "Плохое самочувствие отмечено $ill раза за месяц"))
        val moods = entries.filter { it.mood != 0 && (age(it) ?: 999.0) <= 14 }
        if (moods.size >= 3 && moods.count { it.mood == 3 } * 2 >= moods.size) add(Note(true, "Настроение за 2 недели чаще плохое"))

        if (entries.isNotEmpty()) {
            val lastCheck = entries.filter { type(it) in listOf(EventType.CHECKUP, EventType.VACCINATION) }.mapNotNull { age(it) }.minOrNull()
            if (lastCheck == null || lastCheck > 365) add(Note(true, "Больше года нет осмотра или прививки"))
        }
    }

    /** Готовый текст для экрана: строки с выводами и общий светофор. */
    fun report(entries: List<DiaryEntry>, now: Date = Date()): List<String> {
        if (entries.size < 3) return listOf("Добавьте ещё несколько записей, и появится анализ.")
        val n = notes(entries, now)
        val flags = n.count { it.attention }
        val head = when { flags == 0 -> "🟢 Всё выглядит спокойно"; flags == 1 -> "🟡 Есть на что обратить внимание"; else -> "🔴 Стоит показать питомца врачу" }
        val f = forecast(entries)?.takeIf { it.r2 >= 0.5 }
        return buildList {
            add(head)
            n.forEach { add((if (it.attention) "⚠️ " else "✓ ") + it.text) }
            if (f != null) add("📈 Прогноз веса через 30 дн.: ${"%.1f".format(f.kg)} кг (точность модели R² = ${"%.2f".format(f.r2)})")
            add("Это статистика по вашим записям, а не диагноз.")
        }
    }

    /** Корень средней квадратичной ошибки: для оценки качества модели. */
    fun rmse(actual: List<Double>, predicted: List<Double>): Double =
        sqrt(actual.zip(predicted).sumOf { (a, p) -> (a - p) * (a - p) } / actual.size)
}
