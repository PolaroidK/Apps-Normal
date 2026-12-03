package de.solvex.plansync.ui.screens.main

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.solvex.plansync.data.Shift
import de.solvex.plansync.ui.screens.ViewMode
import de.solvex.plansync.ui.viewmodel.SyncConnectionState
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DashboardContent(
    shifts: List<Shift>,
    name: String,
    company: String,
    mode: ViewMode,
    onModeChange: (ViewMode) -> Unit,
    pager: PagerState,
    weekPager: PagerState,
    start: LocalDate,
    startMon: LocalDate,
    holidays: Map<LocalDate, String>,
    currentUserId: String,
    sync: SyncConnectionState,
    gid: String?,
    compact: Boolean,
    onShift: (Shift) -> Unit,
    onAddClick: () -> Unit,
    monthPager: PagerState = rememberPagerState(initialPage = 5000) { 10000 },
    startMonth: YearMonth = YearMonth.now(),
    selectedDate: LocalDate = LocalDate.now(),
    onMonthDayClick: (LocalDate) -> Unit = {},
    onDateAdd: (LocalDate) -> Unit = { onAddClick() },
    onMonthDetails: (LocalDate) -> Unit = {},
    onSharingSettings: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    if (mode == ViewMode.WEEK && gid.isNullOrBlank()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Gemeinsam planen", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Du nutzt PlanSync aktuell alleine. Deinen Dienstplan und deine Arbeitszeit kannst du vollständig ohne Partner verwalten.",
                style = MaterialTheme.typography.bodyLarge)
            Text("Wenn du später Schichten vergleichen möchtest, kannst du unter Einstellungen → Partner & Synchronisierung eine Person verbinden.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            onSharingSettings?.let { open ->
                FilledTonalButton(onClick = open) { Text("Einstellungen öffnen") }
            }
            OutlinedButton(onClick = { onModeChange(ViewMode.DAY) }) { Text("Zum eigenen Plan") }
        }
        return
    }
    val compactMonth = compact && mode == ViewMode.MONTH
    val displayedMonth = when (mode) {
        ViewMode.MONTH -> startMonth.plusMonths((monthPager.currentPage - 5000).toLong())
        ViewMode.DAY -> YearMonth.from(start.plusDays(pager.currentPage.toLong()))
        ViewMode.WEEK -> YearMonth.from(startMon.plusWeeks((weekPager.currentPage - 5000).toLong()).plusDays(3))
    }
    val monthTitle = displayedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMAN))

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            val partner = shifts.firstOrNull { it.userId != currentUserId }?.userName ?: "Partner"
            if (sync == SyncConnectionState.ERROR) {
                SyncStatusBanner(sync, gid, partner)
                Spacer(Modifier.height(8.dp))
            }
            if (mode == ViewMode.WEEK) {
                val weekStart = startMon.plusWeeks((weekPager.currentPage - 5000).toLong())
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { scope.launch { weekPager.animateScrollToPage(weekPager.currentPage - 1) } }, enabled = weekPager.currentPage > 0) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Vorherige Woche")
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Wochenvergleich", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        val format = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.GERMAN)
                        Text("${weekStart.format(format)} – ${weekStart.plusDays(6).format(format)}", style = MaterialTheme.typography.bodyMedium)
                    }
                    IconButton(onClick = { scope.launch { weekPager.animateScrollToPage(weekPager.currentPage + 1) } }, enabled = weekPager.currentPage < weekPager.pageCount - 1) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Nächste Woche")
                    }
                }
            } else ScheduleControls(
                monthTitle = if (mode == ViewMode.DAY) "Hallo $name" else monthTitle.replaceFirstChar { it.titlecase(Locale.GERMAN) },
                mode = mode, onModeChange = onModeChange, onAdd = onAddClick,
                previousMonth = if (compactMonth && monthPager.currentPage > 0) {
                    { scope.launch { monthPager.animateScrollToPage(monthPager.currentPage - 1) } }
                } else null,
                nextMonth = if (compactMonth && monthPager.currentPage < monthPager.pageCount - 1) {
                    { scope.launch { monthPager.animateScrollToPage(monthPager.currentPage + 1) } }
                } else null
            )
        }
        when (mode) {
            ViewMode.MONTH -> {
                MonthCalendar(
                    shifts = shifts, monthPager = monthPager, startMonth = startMonth,
                    currentUserId = currentUserId, currentUserName = name,
                    holidays = holidays, selectedDate = selectedDate,
                    onDayClick = onMonthDayClick, compact = compactMonth, modifier = Modifier.weight(1f),
                    onAdd = onDateAdd, onShift = onShift, onDetails = onMonthDetails
                )
            }
            ViewMode.DAY -> {
                HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { p ->
                    PersonalScheduleOverview(shifts, start.plusDays(p.toLong()), currentUserId,
                        holidays, onShift, onDateAdd)
                }
            }
            ViewMode.WEEK -> {
                HorizontalPager(state = weekPager, modifier = Modifier.weight(1f)) { p ->
                    WeekComparisonView(
                        shifts = shifts,
                        startDate = startMon.plusWeeks((p - 5000).toLong()),
                        currentUserId = currentUserId,
                        currentUserName = name,
                        holidays = holidays,
                        hasPartner = !gid.isNullOrBlank(),
                        onShiftClick = onShift
                    )
                }
            }
        }
    }
}

/** Direct view selection and a labelled action, using the active palette throughout. */
@Composable
fun ScheduleControls(
    monthTitle: String,
    mode: ViewMode,
    onModeChange: (ViewMode) -> Unit,
    onAdd: () -> Unit,
    previousMonth: (() -> Unit)? = null,
    nextMonth: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth >= 620.dp
        val inlineAction = maxWidth >= 340.dp * LocalDensity.current.fontScale
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(monthTitle, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                if (wide) ViewModeSelector(mode, onModeChange, Modifier.width(216.dp))
                if (previousMonth != null) IconButton(onClick = previousMonth) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Vorheriger Monat", tint = colors.onSurface)
                }
                if (nextMonth != null) IconButton(onClick = nextMonth) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Nächster Monat", tint = colors.onSurface)
                }
                if (wide || inlineAction) AddShiftButton(onAdd)
            }
            if (!wide) {
                if (!inlineAction) AddShiftButton(onAdd, Modifier.align(Alignment.End))
                ViewModeSelector(mode, onModeChange, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun AddShiftButton(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    TextButton(onClick = onAdd, modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        colors = ButtonDefaults.textButtonColors(
            contentColor = de.solvex.plansync.ui.theme.readableShiftColor(colors.primary, colors.background))) {
        Icon(Icons.Default.Add, null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Schicht eintragen", style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun ViewModeSelector(mode: ViewMode, onModeChange: (ViewMode) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier, shape = RoundedCornerShape(16.dp), color = colors.surfaceVariant) {
        Row(Modifier.selectableGroup().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(ViewMode.DAY, ViewMode.MONTH).forEach { entry ->
                val selected = entry == mode
                Surface(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .selectable(selected = selected, role = Role.Tab, onClick = { onModeChange(entry) }),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) colors.primaryContainer else colors.surfaceVariant,
                    contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant
                ) {
                    Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 4.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center) {
                        Text(entry.label, style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
    }
}
