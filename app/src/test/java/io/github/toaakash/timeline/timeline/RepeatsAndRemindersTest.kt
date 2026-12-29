package io.github.toaakash.timeline.timeline

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Yearly returns and reminders (F28–F35, F79, F80). */
class RepeatsAndRemindersTest {
    private fun day(text: String) = LocalDate.parse(text)
    private fun at(text: String) = LocalDateTime.parse(text)
    private fun card(date: String, repeats: Boolean = true, reminder: Reminder? = null, id: Long = 1) = Card(
        id, "t", "Asha", DatePoint(day(date), DatePrecision.Day),
        type = CardType.Birthday, repeatsYearly = repeats, reminder = reminder,
    )

    @Test
    fun `a birthday returns every year up to the limit`() {
        val all = listOf(card("2020-05-10")).withReturns(day("2023-05-10"))
        assertEquals(listOf("2020-05-10", "2021-05-10", "2022-05-10", "2023-05-10").map(::day), all.map { it.start.date })
        assertEquals(listOf(0, 1, 2, 3), all.map { it.occurrence })
        assertEquals(4, all.map { it.key }.distinct().size)
    }

    @Test
    fun `29 February falls on the 28th and goes back in leap years`() {
        val dates = listOf(card("2020-02-29")).withReturns(day("2024-12-31")).map { it.start.date.toString() }
        assertEquals(listOf("2020-02-29", "2021-02-28", "2022-02-28", "2023-02-28", "2024-02-29"), dates)
    }

    @Test
    fun `only repeating single-day cards return`() {
        assertTrue(card("2020-05-10", repeats = false).returnsBetween(day("2020-01-01"), day("2030-01-01")).isEmpty())
        val month = card("2020-05-10").copy(start = DatePoint(day("2020-05-10"), DatePrecision.Month))
        assertTrue(month.returnsBetween(day("2020-01-01"), day("2030-01-01")).isEmpty())
        assertEquals(false, month.withValidFields().repeatsYearly)
    }

    @Test
    fun `the next return counts today`() {
        val card = card("1990-03-03")
        assertEquals(36, card.nextReturn(day("2026-03-03"))?.occurrence)
        assertEquals(37, card.nextReturn(day("2026-03-04"))?.occurrence)
        // The day itself is still ahead, so the first return is the year after it.
        assertNull(card("2030-03-03").nextReturn(day("2026-01-01")))
    }

    @Test
    fun `returns get a little less room than the day itself`() {
        val card = card("2020-05-10").copy(importance = 5)
        assertEquals(5, card.layoutImportance)
        assertEquals(3, card.returning(1).layoutImportance)
        assertEquals(1, card.copy(importance = 1).returning(1).layoutImportance)
    }

    @Test
    fun `birthdays and anniversaries repeat unless the user says otherwise`() {
        assertEquals(setOf(CardType.Birthday, CardType.Anniversary), CardType.entries.filter { it.usuallyRepeats }.toSet())
    }

    @Test
    fun `a reminder before new year is for the return after it`() {
        val card = card("1990-01-02", reminder = Reminder(3, LocalTime.of(9, 0)))
        val due = dueReminders(listOf(card), at("2025-12-30T08:59"), at("2025-12-30T09:00")).single()
        assertEquals(36, due.card.occurrence)
        assertEquals(at("2025-12-30T09:00"), due.at)
    }

    @Test
    fun `a reminder comes due once`() {
        val card = card("2026-05-10", repeats = false, reminder = Reminder(0, LocalTime.of(9, 0)))
        assertEquals(1, dueReminders(listOf(card), at("2026-05-10T08:00"), at("2026-05-10T09:00")).size)
        assertTrue(dueReminders(listOf(card), at("2026-05-10T09:00"), at("2026-05-11T09:00")).isEmpty())
        assertTrue(dueReminders(listOf(card.copy(deletedAt = 1L)), at("2026-05-10T08:00"), at("2026-05-10T09:00")).isEmpty())
    }

    @Test
    fun `the next reminder is the earliest one ahead`() {
        val yearly = card("1990-05-10", reminder = Reminder(1, LocalTime.of(9, 0)))
        val once = card("2026-04-01", repeats = false, reminder = Reminder(0, LocalTime.of(20, 30)), id = 2)
        val both = listOf(yearly, once)
        assertEquals(at("2026-04-01T20:30"), nextReminder(both, at("2026-01-01T00:00")))
        assertEquals(at("2026-05-09T09:00"), nextReminder(both, at("2026-04-01T20:30")))
        assertEquals(at("2027-05-09T09:00"), nextReminder(both, at("2026-05-09T09:00")))
        assertNull(nextReminder(listOf(once), at("2026-04-02T00:00")))
    }
}
