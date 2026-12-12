package com.example.petdiary

import com.example.petdiary.data.DiaryEntry
import com.example.petdiary.data.PetLogic
import org.junit.Assert.assertEquals
import org.junit.Test

class PetLogicTest {
    private fun entry(date: String) = DiaryEntry(petId = 1, date = date, title = date, description = "")

    @Test fun historyIsSortedByRealDate() {
        val sorted = PetLogic.newestFirst(listOf(entry("30.01.2026"), entry("02.12.2026"), entry("15.06.2025")))
        assertEquals(listOf("02.12.2026", "30.01.2026", "15.06.2025"), sorted.map { it.date })
    }

    @Test fun impossibleDatesAreRejected() {
        assertEquals(null, PetLogic.parseDate("31.02.2026"))
        assertEquals(null, PetLogic.parseDate("вчера"))
    }

    @Test fun weightAcceptsComma() = assertEquals(4.5, PetLogic.parseWeight("4,5"))

    @Test fun ageUsesRussianPlurals() {
        val now = PetLogic.parseDate("10.12.2026")!!
        assertEquals("2 года", PetLogic.ageText("01.01.2024", now))
        assertEquals("5 мес.", PetLogic.ageText("01.07.2026", now))
    }

    @Test fun onlyDogsGetWalkReminders() {
        assertEquals(true, PetLogic.needsWalks("Собака"))
        assertEquals(false, PetLogic.needsWalks("Кошка"))
    }
}
