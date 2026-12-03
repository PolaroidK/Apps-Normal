package de.solvex.plansync.funktionen.kalender

import de.solvex.plansync.ui.screens.main.*
import androidx.compose.foundation.pager.PagerState
import de.solvex.plansync.ui.screens.ViewMode
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CalendarNavigationTest {
    @Test(timeout = 2000) fun switchesToEveryViewBeforeAnyPagerHasBeenLaidOut() {
        val anchor = LocalDate.of(2026, 9, 6)
        val date = LocalDate.of(2026, 10, 14)
        val day = PagerState(currentPage = 5000) { 10000 }
        val week = PagerState(currentPage = 5000) { 10000 }
        val month = PagerState(currentPage = 5000) { 10000 }
        var selected = ViewMode.DAY
        // No Compose layout is attached: this is exactly the state of a hidden view.
        for (mode in listOf(ViewMode.WEEK, ViewMode.MONTH, ViewMode.DAY, ViewMode.MONTH, ViewMode.WEEK)) {
            selectCalendarView(mode, anchor, date, day, week, month) { selected = it }
            assertEquals(mode, selected)
            assertEquals(date, calendarFocusDate(selected, anchor, day.currentPage,
                week.currentPage, month.currentPage, date))
        }
        // Today must also work when returning from a screen with no visible pager.
        for (mode in ViewMode.entries) {
            selectCalendarView(mode, anchor, anchor, day, week, month) { selected = it }
            assertEquals(anchor, calendarFocusDate(selected, anchor, day.currentPage,
                week.currentPage, month.currentPage, anchor))
        }
    }
}
