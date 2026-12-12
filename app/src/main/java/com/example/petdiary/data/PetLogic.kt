package com.example.petdiary.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object PetLogic {
    /** Даты хранятся в ISO (гггг-мм-дд): они сортируются как строки и не зависят от языка телефона. */
    private const val ISO = "yyyy-MM-dd"

    // Форматтеры дороги в создании, а SimpleDateFormat не потокобезопасен: держим по одному на поток.
    private val isoFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat(ISO, Locale.US).apply { isLenient = false }
    }
    private val isoPattern = Regex("""\d{4}-\d{2}-\d{2}""")
    private val displayFormats = object : ThreadLocal<HashMap<Locale, java.text.DateFormat>>() {
        override fun initialValue() = HashMap<Locale, java.text.DateFormat>()
    }

    fun parseDate(s: String): Date? {
        if (!isoPattern.matches(s)) return null
        return runCatching { isoFormat.get()!!.parse(s) }.getOrNull()
    }

    fun toIso(d: Date): String = isoFormat.get()!!.format(d)

    fun toIso(y: Int, month0: Int, day: Int): String = "%04d-%02d-%02d".format(Locale.US, y, month0 + 1, day)

    /** Дата в формате телефона пользователя (12 дек. 2026 / Dec 12, 2026). */
    fun display(iso: String, locale: Locale = Locale.getDefault()): String =
        parseDate(iso)?.let { d ->
            displayFormats.get()!!.getOrPut(locale) { java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, locale) }.format(d)
        } ?: iso

    /** ISO-даты сортируются как строки, поэтому разбирать их при каждом сравнении не нужно. */
    fun newestFirst(list: List<DiaryEntry>): List<DiaryEntry> =
        list.sortedWith(compareByDescending<DiaryEntry> { it.date }.thenByDescending { it.id })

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

    private val fmt get() = isoFormat.get()!!

    private fun typeOf(e: DiaryEntry) = runCatching { EventType.valueOf(e.eventType) }.getOrDefault(EventType.OTHER)

    /** Сколько дней подряд (до сегодня; вчера тоже засчитывается) есть хотя бы одна запись. */
    fun streak(entries: List<DiaryEntry>, today: Date = Date()): Int {
        val days = entries.map { it.date }.toSet()
        val c = Calendar.getInstance().apply { time = today }
        if (fmt.format(c.time) !in days) c.add(Calendar.DAY_OF_YEAR, -1)
        var n = 0
        while (fmt.format(c.time) in days) { n++; c.add(Calendar.DAY_OF_YEAR, -1) }
        return n
    }

    /** «Кормление ✅ · Прогулка ⬜ · Лекарство ⬜» */
    fun todaySummary(entries: List<DiaryEntry>, today: Date = Date()): String {
        val done = entries.filter { it.date == fmt.format(today) }.map { typeOf(it) }.toSet()
        return listOf(EventType.FEEDING, EventType.WALK, EventType.MEDICINE)
            .joinToString(" · ") { "${it.displayName()} ${if (it in done) "✅" else "⬜"}" }
    }

    fun search(entries: List<DiaryEntry>, query: String): List<DiaryEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return entries
        return entries.filter {
            q in it.date || q in display(it.date).lowercase() || q in it.title.lowercase() || q in it.description.lowercase() || q in typeOf(it).displayName().lowercase()
        }
    }

    /** Текстовый отчёт для врача: последние записи и вес. */
    fun vetReport(pet: Pet, entries: List<DiaryEntry>): String = buildString {
        appendLine("Дневник питомца: ${pet.name}")
        appendLine(listOfNotNull(pet.species.ifBlank { null }, pet.breed.ifBlank { null }, ageText(pet.birthDate)).joinToString(", "))
        val weights = newestFirst(entries).filter { it.weight != null }.take(5)
        if (weights.isNotEmpty()) appendLine("Вес: " + weights.joinToString("; ") { "${display(it.date)} — ${it.weight} кг" })
        appendLine()
        newestFirst(entries).take(50).forEach {
            appendLine("${display(it.date)} · ${typeOf(it).displayName()} · ${it.title}" + if (it.description.isBlank()) "" else " — ${it.description}")
        }
    }

    /** Ближайший момент срабатывания ежедневного напоминания (мс). */
    fun nextTrigger(hour: Int, minute: Int, now: Long): Long {
        val c = Calendar.getInstance().apply {
            timeInMillis = now; set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        if (c.timeInMillis <= now) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    data class Template(val type: EventType, val title: String, val description: String)

    val templates = listOf(
        Template(EventType.FEEDING, "Утреннее кормление", "Сухой корм по норме"),
        Template(EventType.FEEDING, "Вечернее кормление", ""),
        Template(EventType.WALK, "Прогулка 30 минут", "Обычный маршрут"),
        Template(EventType.MEDICINE, "Таблетка по схеме", "Дозировка: "),
        Template(EventType.VACCINATION, "Плановая вакцинация", "Вакцина: "),
        Template(EventType.PARASITES, "Обработка от блох и клещей", ""),
        Template(EventType.GROOMING, "Груминг", ""),
        Template(EventType.ILLNESS, "Симптомы", "Что заметили: ")
    )

    /** Дней до ближайшего дня рождения (0 — сегодня); null, если дата рождения не задана. */
    fun daysToBirthday(birth: String, now: Date = Date()): Int? {
        val b = Calendar.getInstance().apply { time = parseDate(birth) ?: return null }
        val today = Calendar.getInstance().apply {
            time = now; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val next = Calendar.getInstance().apply {
            time = today.time; set(Calendar.MONTH, b[Calendar.MONTH]); set(Calendar.DAY_OF_MONTH, b[Calendar.DAY_OF_MONTH])
        }
        if (next.before(today)) next.add(Calendar.YEAR, 1)
        return Math.round((next.timeInMillis - today.timeInMillis) / 86_400_000.0).toInt()
    }

    fun longestStreak(entries: List<DiaryEntry>): Int {
        val days = entries.mapNotNull { parseDate(it.date)?.time }.toSortedSet().toList()
        var best = 0; var cur = 0; var prev = 0L
        for (d in days) {
            cur = if (prev != 0L && Math.round((d - prev) / 86_400_000.0) == 1L) cur + 1 else 1
            best = maxOf(best, cur); prev = d
        }
        return best
    }

    /** Значки за заботу: чем больше записей и разных видов ухода, тем больше значков. */
    fun badges(entries: List<DiaryEntry>): List<String> = buildList {
        val n = entries.size
        if (n >= 1) add("🥇 Первая запись")
        if (n >= 10) add("🔟 10 записей")
        if (n >= 100) add("💯 100 записей")
        if (entries.count { typeOf(it) == EventType.WALK } >= 7) add("🦮 7 прогулок")
        if (entries.any { typeOf(it) == EventType.VACCINATION }) add("🛡️ Привит")
        if (longestStreak(entries) >= 7) add("🔥 7 дней подряд")
    }
}
