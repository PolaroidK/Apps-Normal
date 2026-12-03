package de.solvex.plansync.ui.screens

import de.solvex.plansync.domain.AdditionalShiftSummary

import de.solvex.plansync.domain.VacationSummary

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import de.solvex.plansync.data.Shift
import de.solvex.plansync.ui.components.AddShiftDialog
import de.solvex.plansync.ui.screens.main.*
import de.solvex.plansync.ui.viewmodel.*
import de.solvex.plansync.util.ShiftReminderManager
import de.solvex.plansync.wear.WearSyncBridge
import de.solvex.plansync.widget.PlanSyncWidgetBridge
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

enum class MainSubScreen { DASHBOARD, WORKTIME, SETTINGS }
enum class ViewMode(val label: String) { DAY("Tag"), WEEK("Woche"), MONTH("Monat") }

@Composable
fun MainScreen(
    viewModel: ShiftViewModel = viewModel(),
    initialShiftId: String? = null,
    onShiftViewHandled: () -> Unit = {},
    onLogout: () -> Unit = {}
) {
    val shifts by viewModel.shifts.collectAsState(); val curMon by viewModel.currentMonth.collectAsState()
    val curName by viewModel.currentUserName.collectAsState(); val curComp by viewModel.currentUserCompany.collectAsState()
    val weekly by viewModel.currentUserWeeklyHours.collectAsState(); val days by viewModel.currentUserWorkingDays.collectAsState()
    val syncState by viewModel.syncConnectionState.collectAsState(); val syncGid by viewModel.syncGroupId.collectAsState()
    val theme by viewModel.themeName.collectAsState(); val isDark by viewModel.isDarkMode.collectAsState()
    val codeState by viewModel.syncCodeState.collectAsState(); val codeVis by viewModel.isSyncCodeVisible.collectAsState()
    val wearPair by viewModel.wearPairingCode.collectAsState(); val wearLink by viewModel.isWearLinked.collectAsState()
    val lastMsg by viewModel.lastStatusMessage.collectAsState(); val incReq by viewModel.incomingRequest.collectAsState()
    val holidays by viewModel.holidays.collectAsState(); val myCode by viewModel.mySyncCode.collectAsState()
    val vacAn by viewModel.vacationDaysAnnual.collectAsState(); val vacCa by viewModel.vacationDaysCarryover.collectAsState()
    val vacTa by viewModel.vacationDaysTakenBeforePlanSync.collectAsState(); val state by viewModel.currentUserState.collectAsState()
    
    val workRules by viewModel.workTimeRules.collectAsState()
    val companyLogo by viewModel.companyLogo.collectAsState()
    val vacation = remember(shifts, curMon, vacAn, vacCa, vacTa, workRules, weekly, days) {
        viewModel.getVacationSummary()
    }
    val addSum = remember(shifts, curMon) { viewModel.getAdditionalShiftSummary(curMon) }
    
    var sub by rememberSaveable { mutableStateOf(MainSubScreen.DASHBOARD) }; var mode by rememberSaveable { mutableStateOf(ViewMode.DAY) }
    var editS by remember { mutableStateOf<Shift?>(null) }; var viewS by remember { mutableStateOf<Shift?>(null) }
    var monthDay by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedDate by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var selD by remember { mutableStateOf(LocalDate.now()) }
    var showA by remember { mutableStateOf(false) }; var showE by remember { mutableStateOf(false) }; var expN by remember { mutableStateOf(curName) }
    
    val context = LocalContext.current; val scope = rememberCoroutineScope(); val snack = remember { SnackbarHostState() }
    val compact = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } < 520.dp

    LaunchedEffect(Unit) { viewModel.startForCurrentUser() }

    LaunchedEffect(shifts, initialShiftId) {
        if (initialShiftId != null) {
            val shift = shifts.find { it.id == initialShiftId }
            if (shift != null) {
                if (shift.userId == viewModel.getCurrentUserId()) editS = shift else viewS = shift
                onShiftViewHandled()
            }
        }
    }

    LaunchedEffect(shifts, curName, curComp) {
        val uid = viewModel.getCurrentUserId(); val gid = syncGid ?: uid
        WearSyncBridge.publishScheduleSnapshot(context.applicationContext, uid, gid, curName, curComp, theme, shifts)
        PlanSyncWidgetBridge.publishSnapshot(context.applicationContext, uid, curName, curComp, shifts)
        ShiftReminderManager.scheduleReminder(context.applicationContext, shifts.filter { it.userId == uid && (it.startTimeEpoch * 1000) > System.currentTimeMillis() }.minByOrNull { it.startTimeEpoch })
    }

    val pager = rememberPagerState(initialPage = 5000) { 10000 }; val weekP = rememberPagerState(initialPage = 5000) { 10000 }
    val monthP = rememberPagerState(initialPage = 5000) { 10000 }
    val anchorDate by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val anchor = LocalDate.parse(anchorDate)
    val startD = anchor.minusDays(5000)
    val startM = anchor.minusDays((anchor.dayOfWeek.value - 1).toLong())
    val startMonth = YearMonth.from(anchor)

    fun focusedDate(): LocalDate = calendarFocusDate(
        mode, anchor, pager.currentPage, weekP.currentPage, monthP.currentPage, LocalDate.parse(selectedDate)
    )
    fun changeMode(next: ViewMode) {
        val date = focusedDate()
        selectedDate = date.toString()
        selectCalendarView(next, anchor, date, pager, weekP, monthP) { mode = it }
    }
    
    LaunchedEffect(lastMsg) { lastMsg?.let { snack.showSnackbar(it); viewModel.clearStatusMessage() } }

    BackHandler { if (sub != MainSubScreen.DASHBOARD) sub = MainSubScreen.DASHBOARD else if (mode != ViewMode.DAY) changeMode(ViewMode.DAY) }

    val monthLandscape = compact && sub == MainSubScreen.DASHBOARD && mode == ViewMode.MONTH
    val goToToday: () -> Unit = {
        sub = MainSubScreen.DASHBOARD
        val today = LocalDate.now()
        selectedDate = today.toString()
        selectCalendarView(if (mode == ViewMode.WEEK) ViewMode.DAY else mode, anchor, today, pager, weekP, monthP) { mode = it }
    }
    CompositionLocalProvider(de.solvex.plansync.ui.components.LocalCompanyLogos provides mapOf(curComp to companyLogo)) {
    Scaffold(
        topBar = { if (!monthLandscape) MainTopBar(theme, sub, onLogout, onBack = { sub = MainSubScreen.DASHBOARD }, onSettings = { sub = MainSubScreen.SETTINGS }) },
        bottomBar = {
            if (!monthLandscape) MainBottomBar(sub, { sub = it }, goToToday, shared = mode == ViewMode.WEEK, onShared = { sub = MainSubScreen.DASHBOARD; changeMode(ViewMode.WEEK) })
        },
        snackbarHost = { SnackbarHost(snack) }
    ) { p ->
        Row(Modifier.padding(p)) {
            if (monthLandscape) MainCalendarRail({ sub = MainSubScreen.WORKTIME }, goToToday, { sub = MainSubScreen.SETTINGS }, onShared = { sub = MainSubScreen.DASHBOARD; changeMode(ViewMode.WEEK) })
            Box(Modifier.weight(1f)) {
                when (sub) {
                    MainSubScreen.DASHBOARD -> DashboardContent(
                        shifts = shifts,
                        name = curName,
                        company = curComp,
                        mode = mode,
                        onModeChange = ::changeMode,
                        pager = pager,
                        weekPager = weekP,
                        monthPager = monthP,
                        startMonth = startMonth,
                        selectedDate = LocalDate.parse(selectedDate),
                        onMonthDayClick = { selectedDate = it.toString() },
                        onDateAdd = { selD = it; showA = true },
                        onMonthDetails = { monthDay = it.toString() },
                        onSharingSettings = { sub = MainSubScreen.SETTINGS },
                        start = startD,
                        startMon = startM,
                        holidays = holidays,
                        currentUserId = viewModel.getCurrentUserId(),
                        sync = syncState,
                        gid = syncGid,
                        compact = compact,
                        onShift = { if (it.userId == viewModel.getCurrentUserId()) editS = it else viewS = it },
                        onAddClick = {
                            selD = focusedDate()
                            showA = true
                        }
                    )
                    MainSubScreen.WORKTIME -> WorkTimePage(curMon, viewModel.getWorkedHoursSoFar(curMon), viewModel.getTotalHoursForMonth(curMon), viewModel.getMonthlyTargetHours(curMon, weekly, days, curComp), weekly, days, vacation, curComp, addSum, workRule = viewModel.workRule(curMon.atDay(1))) { showE = true }
                    MainSubScreen.SETTINGS -> SettingsPage(
                        syncConnectionState = syncState,
                        isWearLinked = wearLink,
                        currentThemeName = theme,
                        isDarkMode = isDark,
                        syncCode = myCode,
                        syncCodeState = codeState,
                        isSyncCodeVisible = codeVis,
                        wearPairingCode = wearPair,
                        syncGroupId = syncGid,
                        initialName = curName,
                        initialWeeklyHours = weekly,
                        initialWorkingDays = days,
                        initialState = state,
                        initialCompany = curComp,
                        initialVacationAnnual = vacAn,
                        initialVacationCarryover = vacCa,
                        initialVacationTakenBefore = vacTa,
                        vacationSummary = vacation,
                        onThemeSelected = { viewModel.setThemeColor(it) },
                        onDarkModeChanged = { viewModel.setDarkMode(it) },
                        onOpenWeb = { context.startActivity(Intent(Intent.ACTION_VIEW, "https://plansync-2b78f.web.app".toUri())) },
                        onOpenImpressum = { context.startActivity(Intent(Intent.ACTION_VIEW, "https://plansync-2b78f.web.app/impressum".toUri())) },
                        onOpenDatenschutz = { context.startActivity(Intent(Intent.ACTION_VIEW, "https://plansync-2b78f.web.app/datenschutz".toUri())) },
                        onShowSyncCode = { viewModel.showSyncCode() },
                        onRefreshSyncCode = { viewModel.refreshSyncCode() },
                        onCreateWearPairingCode = { viewModel.createWearPairingCode() },
                        onUnlinkPartner = { viewModel.unlinkPartner() },
                        onUnlinkWear = { viewModel.unlinkWear() },
                        onShareCode = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                putExtra(Intent.EXTRA_TEXT, "Hey, mein Code ist $myCode")
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Code teilen"))
                        },
                        onLinkPartner = { partnerCode ->
                            viewModel.linkWithPartner(partnerCode) { _, msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        workTimeRules = workRules,
                        companyLogo = companyLogo,
                        onSaveProfile = { n, w, d, s, c, va, vc, vt, rule, logo ->
                            viewModel.saveProfile(n,w,d,s,c,va,vc,vt,rule,logo) { message -> scope.launch { snack.showSnackbar(message) } }
                        }
                    )
                }
            }
        }
    }

    if (incReq != null) AlertDialog(onDismissRequest = { }, title = { Text("Sync") }, text = { Text("Anfrage?") }, confirmButton = { Button(onClick = { viewModel.acceptLinkRequest { _, m -> Toast.makeText(context, m, Toast.LENGTH_SHORT).show() } }) { Text("Ja") } }, dismissButton = { TextButton(onClick = { viewModel.declineLinkRequest() }) { Text("Nein") } })
    if (showA || editS != null) AddShiftDialog(editS, editS?.startTime?.toLocalDate() ?: selD, curComp, viewModel.getAvailableShiftsForCompany(curComp), { showA = false; editS = null }, { viewModel.addShift(it); showA = false; editS = null }, { t, s, e, sk -> viewModel.addShiftsInRange(t, s, e, sk); showA = false }, { s, e -> viewModel.deleteShiftsInRange(s, e); showA = false }, { viewModel.deleteShift(it) }, previousShifts = shifts.filter { it.userId == viewModel.getCurrentUserId() && it.company == curComp })
    viewS?.let { ShiftDetailDialog(it) { viewS = null } }
    monthDay?.let { dateString ->
        val date = LocalDate.parse(dateString)
        MonthDaySheet(
            date = date,
            shifts = shifts.filter { it.startTime.toLocalDate() == date },
            currentUserId = viewModel.getCurrentUserId(),
            currentUserName = curName,
            holiday = holidays[date],
            onDismiss = { monthDay = null },
            onAdd = { selD = date; monthDay = null; showA = true },
            onShift = { monthDay = null; if (it.userId == viewModel.getCurrentUserId()) editS = it else viewS = it }
        )
    }
    if (showE) ExportDialog(curMon, expN, { expN = it }, curComp, shifts, viewModel, viewModel.getWorkedHoursSoFar(curMon), viewModel.getTotalHoursForMonth(curMon), viewModel.getMonthlyTargetHours(curMon, weekly, days, curComp), vacation, addSum, weekly, days) { showE = false }
    }
}
