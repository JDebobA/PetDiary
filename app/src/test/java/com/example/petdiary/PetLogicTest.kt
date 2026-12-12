package com.example.petdiary

import com.example.petdiary.data.DiaryEntry
import com.example.petdiary.data.PetLogic
import org.junit.Assert.assertEquals
import org.junit.Test

class PetLogicTest {
    private fun entry(date: String) = DiaryEntry(petId = 1, date = date, title = date, description = "")

    @Test fun historyIsSortedByRealDate() {
        val sorted = PetLogic.newestFirst(listOf(entry("2026-01-30"), entry("2026-12-02"), entry("2025-06-15")))
        assertEquals(listOf("2026-12-02", "2026-01-30", "2025-06-15"), sorted.map { it.date })
    }

    @Test fun impossibleDatesAreRejected() {
        assertEquals(null, PetLogic.parseDate("2026-02-31"))
        assertEquals(null, PetLogic.parseDate("вчера"))
    }

    @Test fun weightAcceptsComma() = assertEquals(4.5, PetLogic.parseWeight("4,5"))

    @Test fun ageUsesRussianPlurals() {
        val now = PetLogic.parseDate("2026-12-10")!!
        assertEquals("2 года", PetLogic.ageText("2024-01-01", now))
        assertEquals("5 мес.", PetLogic.ageText("2026-07-01", now))
    }

    @Test fun onlyDogsGetWalkReminders() {
        assertEquals(true, PetLogic.needsWalks("Собака"))
        assertEquals(false, PetLogic.needsWalks("Кошка"))
    }

    private fun typed(date: String, type: String, title: String = "x") =
        DiaryEntry(petId = 1, date = date, title = title, description = "", eventType = type)

    @Test fun streakCountsConsecutiveDays() {
        val today = PetLogic.parseDate("2026-12-10")!!
        val list = listOf("2026-12-10", "2026-12-09", "2026-12-08", "2026-12-05").map { typed(it, "WALK") }
        assertEquals(3, PetLogic.streak(list, today))
        assertEquals(0, PetLogic.streak(listOf(typed("2026-12-01", "WALK")), today))
    }

    @Test fun todaySummaryMarksDoneTypes() {
        val today = PetLogic.parseDate("2026-12-10")!!
        assertEquals("Кормление ✅ · Прогулка ⬜ · Лекарство ⬜", PetLogic.todaySummary(listOf(typed("2026-12-10", "FEEDING")), today))
    }

    @Test fun searchFindsByTitleOrType() {
        val list = listOf(typed("2026-01-01", "CHECKUP", "Ухо"), typed("2026-01-02", "WALK", "Парк"))
        assertEquals(1, PetLogic.search(list, "ухо").size)
        assertEquals(1, PetLogic.search(list, "прогулка").size)
        assertEquals(2, PetLogic.search(list, "  ").size)
    }

    @Test fun badgesAndLongestStreak() {
        val days = (1..7).map { typed("2026-12-%02d".format(it), "WALK") } + typed("2026-12-20", "VACCINATION")
        assertEquals(7, PetLogic.longestStreak(days))
        assertEquals(listOf("🥇 Первая запись", "🦮 7 прогулок", "🛡️ Привит", "🔥 7 дней подряд"), PetLogic.badges(days))
    }

    @Test fun everyEventTypeHasName() =
        com.example.petdiary.data.EventType.values().forEach { assertEquals(false, it.title.isBlank()) }

    @Test fun reminderFiresTodayOrTomorrow() {
        val now = PetLogic.parseDate("2026-12-10")!!.time + 10 * 3_600_000L // 10:00
        val at9 = PetLogic.nextTrigger(9, 0, now)
        val at18 = PetLogic.nextTrigger(18, 0, now)
        assertEquals(true, at9 > now + 20 * 3_600_000L) // 9:00 уже прошло -> завтра
        assertEquals(true, at18 < now + 9 * 3_600_000L) // 18:00 -> сегодня
    }

    @Test fun searchByDate() =
        assertEquals(1, PetLogic.search(listOf(typed("2026-12-05", "WALK"), typed("2026-12-06", "WALK")), "2026-12-05").size)

    @Test fun templatesAreFilled() =
        PetLogic.templates.forEach { assertEquals(false, it.title.isBlank()) }

    @Test fun displayFollowsLocaleAndIsoSortsAsText() {
        assertEquals("Dec 12, 2026", PetLogic.display("2026-12-12", java.util.Locale.US))
        assertEquals("bad", PetLogic.display("bad"))
        assertEquals(true, "2026-01-30" < "2026-12-02")
        assertEquals("2026-03-05", PetLogic.toIso(2026, 2, 5))
    }

    @Test fun birthdayCountdown() {
        val now = PetLogic.parseDate("2026-12-10")!!
        assertEquals(0, PetLogic.daysToBirthday("2020-12-10", now))
        assertEquals(5, PetLogic.daysToBirthday("2021-12-15", now))
        assertEquals(null, PetLogic.daysToBirthday("", now))
    }
}
