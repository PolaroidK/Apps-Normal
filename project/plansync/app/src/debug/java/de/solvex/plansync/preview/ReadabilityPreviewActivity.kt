package de.solvex.plansync.preview

import de.solvex.plansync.domain.AdditionalShiftSummary

import de.solvex.plansync.domain.VacationSummary

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import de.solvex.plansync.ui.screens.*
import de.solvex.plansync.ui.screens.main.*
import de.solvex.plansync.ui.viewmodel.*
import de.solvex.plansync.ui.components.AddShiftDialog
import java.time.YearMonth
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.solvex.plansync.data.*
import de.solvex.plansync.ui.components.ShiftList
import de.solvex.plansync.ui.screens.main.WeekComparisonView
import de.solvex.plansync.ui.theme.*
import java.time.LocalDate
import java.time.ZoneId

val previewThemes = listOf("Puderblau" to ThemeCyan, "Pfirsich" to ThemeOrange,
    "Nebelblau" to ThemeSlate, "Soft Mocha" to ThemeOnyx, "Salbei" to ThemeDarkGreen,
    "Pastell Mauve" to ThemeAnthracite, "Warm Taupe" to ThemeTaupe)
val previewMonday: LocalDate = LocalDate.now().let { it.minusDays((it.dayOfWeek.value - 1).toLong()) }
fun previewShift(type: ShiftType, day: Int = 0, partner: Boolean = false): Shift {
    val start = previewMonday.plusDays(day.toLong()).atTime(6, 30).atZone(ZoneId.systemDefault()).toEpochSecond()
    return Shift(id="$day-$partner", userId=if(partner) "partner" else "me", userName=if(partner) "Yves" else "Alex",
        company=if(type==ShiftType.CUSTOM) "Musterteam" else "B&O Service", type=type,
        customLabel=if(type==ShiftType.CUSTOM) "Objektkontrolle" else "", startTimeEpoch=start,
        endTimeEpoch=start+30600, breakMinutes=30)
}
/** Uses the production screen components and layout, with in-memory sample data only. */
class ReadabilityPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { PlanSyncSampleApp() }
    }
}

@Composable
fun PlanSyncSampleApp(
    themeOverride: Int? = null,
    darkOverride: Boolean? = null,
    modeOverride: ViewMode? = null,
    shiftsOverride: List<Shift>? = null,
    linked: Boolean = true,
    ownName: String = "Alex"
) {
    val themeIds = listOf("cyan", "orange", "slate", "onyx", "darkGreen", "anthracite", "taupe")
    var chosenTheme by remember { mutableIntStateOf(0) }
    val theme=themeOverride ?: chosenTheme
    var dark by remember { mutableStateOf<Boolean?>(false) }
    var sub by remember { mutableStateOf(MainSubScreen.DASHBOARD) }
    var chosenMode by remember { mutableStateOf(ViewMode.DAY) }
    val mode=modeOverride ?: chosenMode
    var edit by remember { mutableStateOf<Shift?>(null) }
    var detail by remember { mutableStateOf<Shift?>(null) }
    var adding by remember { mutableStateOf(false) }
    val today = remember { LocalDate.now() }
    val monday = today.minusDays((today.dayOfWeek.value-1).toLong())
    var shifts by remember { mutableStateOf(buildList {
        for(day in 0..6) {
            val date=monday.plusDays(day.toLong())
            if(day==5 && date!=today) continue
            val type=if(date==today) ShiftType.FREE else listOf(ShiftType.MORNING_3,ShiftType.MIDDLE_2,ShiftType.CUSTOM,ShiftType.VACATION,ShiftType.SICK,ShiftType.FREE,ShiftType.LATE_3)[day]
            fun sample(kind: ShiftType, partner: Boolean): Shift {
                val hour=when(kind) { ShiftType.MIDDLE_2 -> 10; ShiftType.LATE_3 -> 14; else -> 6 }
                val start=date.atTime(hour,30).atZone(ZoneId.systemDefault()).toEpochSecond()
                return previewShift(kind,day,partner).copy(startTimeEpoch=start,endTimeEpoch=start+30600)
            }
            add(sample(type,false))
            if(date==today || day==0) add(sample(ShiftType.MORNING_3,true))
        }
    }) }
    val pager=rememberPagerState(initialPage=5000) { 10000 }
    val weekPager=rememberPagerState(initialPage=5000) { 10000 }
    val monthPager=rememberPagerState(initialPage=5000) { 10000 }
    var selectedDate by remember { mutableStateOf(today) }
    val compact=with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } < 520.dp
    val landscapeMonth=compact && sub==MainSubScreen.DASHBOARD && mode==ViewMode.MONTH
    val vacation=VacationSummary(30.0,0.0,20.0,1.0,29.0,0.0,30.0,1.0,today.year)
    fun selectView(next: ViewMode, date: LocalDate) {
        selectedDate = date
        selectCalendarView(next, today, date, pager, weekPager, monthPager) { chosenMode = it }
    }
    fun changeMode(next: ViewMode) = selectView(next, calendarFocusDate(
        mode, today, pager.currentPage, weekPager.currentPage, monthPager.currentPage, selectedDate
    ))
    val goToday: () -> Unit = { sub=MainSubScreen.DASHBOARD; selectView(if(mode == ViewMode.WEEK) ViewMode.DAY else mode, today) }
    BackHandler(sub!=MainSubScreen.DASHBOARD || mode!=ViewMode.DAY) {
        if(sub!=MainSubScreen.DASHBOARD) sub=MainSubScreen.DASHBOARD else changeMode(ViewMode.DAY)
    }
    PlanSyncTheme(darkTheme=darkOverride ?: dark ?: androidx.compose.foundation.isSystemInDarkTheme(),primaryColor=previewThemes[theme].second) {
        Scaffold(
            topBar={ if(!landscapeMonth) MainTopBar(themeIds[theme],sub,{}, {sub=MainSubScreen.DASHBOARD}, onSettings={sub=MainSubScreen.SETTINGS}) },
            bottomBar={ if(!landscapeMonth) MainBottomBar(sub,{sub=it},goToday, shared=mode==ViewMode.WEEK, onShared={sub=MainSubScreen.DASHBOARD; changeMode(ViewMode.WEEK)}) }
        ) { padding ->
            Row(Modifier.padding(padding)) {
                if(landscapeMonth) MainCalendarRail({sub=MainSubScreen.WORKTIME},goToday,{sub=MainSubScreen.SETTINGS}, onShared={sub=MainSubScreen.DASHBOARD; changeMode(ViewMode.WEEK)})
                Box(Modifier.weight(1f)) {
                    when(sub) {
                        MainSubScreen.DASHBOARD -> DashboardContent(
                            shifts=shiftsOverride ?: shifts,name=ownName,company="B&O Service",mode=mode,
                            onModeChange=::changeMode,
                            pager=pager,weekPager=weekPager,monthPager=monthPager,start=today.minusDays(5000),startMon=monday,
                            holidays=emptyMap(),currentUserId="me",sync=SyncConnectionState.LIVE,gid=if(linked) "local-sample" else null,
                            onSharingSettings={sub=MainSubScreen.SETTINGS},compact=compact,onShift={if(it.userId=="me") edit=it else detail=it},onAddClick={adding=true},
                            selectedDate=selectedDate, onMonthDayClick={date -> selectedDate=date},
                            onDateAdd={ date -> selectedDate=date; adding=true })
                        MainSubScreen.SETTINGS -> SettingsPage(
                            syncConnectionState=SyncConnectionState.LIVE,isWearLinked=false,currentThemeName=themeIds[theme],isDarkMode=darkOverride ?: dark,
                            syncCode="BEISPIEL",syncCodeState=SyncCodeState.ACTIVE,isSyncCodeVisible=false,wearPairingCode=null,syncGroupId="local-sample",
                            initialName="Alex",initialWeeklyHours=40.0,initialWorkingDays=5,initialState="Berlin",initialCompany="B&O Service",
                            initialVacationAnnual=30.0,initialVacationCarryover=0.0,initialVacationTakenBefore=0.0,vacationSummary=vacation,
                            onThemeSelected={chosenTheme=themeIds.indexOf(it).coerceAtLeast(0)},onDarkModeChanged={dark=it},
                            onOpenWeb={},onOpenImpressum={},onOpenDatenschutz={},onShowSyncCode={},onRefreshSyncCode={},onCreateWearPairingCode={},
                            onUnlinkPartner={},onUnlinkWear={},onShareCode={},onLinkPartner={},onSaveProfile={_,_,_,_,_,_,_,_,_,_ -> })
                        MainSubScreen.WORKTIME -> WorkTimePage(YearMonth.now(),24.0,160.0,176.0,40.0,5,vacation,"B&O Service",AdditionalShiftSummary(0,0.0,YearMonth.now())) {}
                    }
                }
            }
        }
        if(adding || edit!=null) AddShiftDialog(initialShift=edit,initialDate=today.plusDays((pager.currentPage-5000).toLong()),userCompany="B&O Service",
            onDismiss={adding=false;edit=null},onConfirm={saved -> shifts=shifts.filterNot { it.id==saved.id }+saved.copy(userId="me",userName="Alex");adding=false;edit=null},
            onDelete={id -> shifts=shifts.filterNot { it.id==id };edit=null})
        detail?.let { ShiftDetailDialog(it) { detail=null } }
    }
}
