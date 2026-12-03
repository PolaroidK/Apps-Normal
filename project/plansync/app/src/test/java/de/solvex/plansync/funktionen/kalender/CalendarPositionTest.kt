package de.solvex.plansync.funktionen.kalender

import de.solvex.plansync.ui.screens.main.*
import de.solvex.plansync.ui.screens.ViewMode
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CalendarPositionTest {
    private val anchor = LocalDate.of(2026, 1, 7)

    @Test fun ausgewaehlterTagBleibtBeimAnsichtswechselErhalten() {
        val date = LocalDate.of(2025, 12, 31)
        val day = calendarPageForDate(ViewMode.DAY, anchor, date)
        val week = calendarPageForDate(ViewMode.WEEK, anchor, date)
        val month = calendarPageForDate(ViewMode.MONTH, anchor, date)
        ViewMode.entries.forEach { mode ->
            assertEquals(date, calendarFocusDate(mode, anchor, day, week, month, date))
        }
    }

    @Test fun sonntagVorDerAktuellenWocheGehoertZurVorwoche() {
        assertEquals(4999, calendarPageForDate(ViewMode.WEEK, anchor, LocalDate.of(2026, 1, 4)))
    }

    @Test fun blaetternWaehltEinenTagImSichtbarenZeitraum() {
        assertEquals(LocalDate.of(2026, 2, 1), calendarFocusDate(ViewMode.MONTH, anchor, 5000, 5000, 5001, anchor))
        assertEquals(LocalDate.of(2026, 1, 12), calendarFocusDate(ViewMode.WEEK, anchor, 5000, 5001, 5000, anchor))
    }

    @Test fun schalttagUndRueckkehrZuHeuteFunktionieren() {
        val leap = LocalDate.of(2024, 2, 29)
        val page = calendarPageForDate(ViewMode.DAY, anchor, leap)
        assertEquals(leap, calendarFocusDate(ViewMode.DAY, anchor, page, 5000, 5000, anchor))
        ViewMode.entries.forEach { mode -> assertEquals(5000, calendarPageForDate(mode, anchor, anchor)) }
    }
}
