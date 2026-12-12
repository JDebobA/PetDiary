package com.example.petdiary.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object PetLogic {
    /** Строгий разбор даты дд.мм.гггг; «31.02.2026» не принимается. */
    fun parseDate(s: String): Date? {
        if (!Regex("""\d{1,2}\.\d{1,2}\.\d{4}""").matches(s)) return null
        val f = SimpleDateFormat("dd.MM.yyyy", Locale.US).apply { isLenient = false }
        return runCatching { f.parse(s) }.getOrNull()
    }

    fun newestFirst(list: List<DiaryEntry>): List<DiaryEntry> =
        list.sortedWith(compareByDescending<DiaryEntry> { parseDate(it.date)?.time ?: Long.MIN_VALUE }.thenByDescending { it.id })

    /** Принимает и «4,5», и «4.5». */
    fun parseWeight(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }

    fun ageText(birth: String, now: Date = Date()): String? {
        val b = Calendar.getInstance().apply { time = parseDate(birth) ?: return null }
        val n = Calendar.getInstance().apply { time = now }
        var months = (n[Calendar.YEAR] - b[Calendar.YEAR]) * 12 + n[Calendar.MONTH] - b[Calendar.MONTH]
        if (n[Calendar.DAY_OF_MONTH] < b[Calendar.DAY_OF_MONTH]) months--
        if (months < 0) return null
        if (months < 12) return "$months мес."
        val y = months / 12
        val word = when {
            y % 100 in 11..14 -> "лет"
            y % 10 == 1 -> "год"
            y % 10 in 2..4 -> "года"
            else -> "лет"
        }
        return "$y $word"
    }

    fun avatar(species: String): String {
        val s = species.trim().lowercase()
        return when {
            needsWalks(s) -> "🐶"
            listOf("кот", "кош", "cat").any { s.startsWith(it) } -> "🐱"
            listOf("попуг", "птиц", "канар").any { s.startsWith(it) } -> "🐦"
            s.startsWith("рыб") -> "🐠"
            listOf("хом", "крыс", "мыш").any { s.startsWith(it) } -> "🐹"
            s.startsWith("крол") -> "🐰"
            else -> "🐾"
        }
    }

    fun needsWalks(species: String): Boolean =
        listOf("соба", "пёс", "пес", "щен", "dog").any { species.trim().lowercase().startsWith(it) }
}
