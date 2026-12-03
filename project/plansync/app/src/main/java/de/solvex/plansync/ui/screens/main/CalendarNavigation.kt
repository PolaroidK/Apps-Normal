package de.solvex.plansync.ui.screens.main

import androidx.compose.foundation.pager.PagerState
import de.solvex.plansync.ui.screens.ViewMode
import java.time.LocalDate

/** Selects a date without waiting for a pager that is not currently composed. */
internal fun selectCalendarView(
    mode: ViewMode,
    anchor: LocalDate,
    date: LocalDate,
    dayPager: PagerState,
    weekPager: PagerState,
    monthPager: PagerState,
    onSelected: (ViewMode) -> Unit
) {
    val target = when (mode) {
        ViewMode.DAY -> dayPager
        ViewMode.WEEK -> weekPager
        ViewMode.MONTH -> monthPager
    }
    // requestScrollToPage also works before the target's first layout. scrollToPage
    // would suspend here, preventing the mode change that attaches that pager.
    target.requestScrollToPage(calendarPageForDate(mode, anchor, date))
    onSelected(mode)
}
