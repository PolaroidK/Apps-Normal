package de.solvex.plansync.ui.viewmodel

import de.solvex.plansync.domain.AdditionalShiftSummary

import de.solvex.plansync.domain.VacationSummary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.solvex.plansync.data.Shift
import de.solvex.plansync.data.ShiftType
import de.solvex.plansync.data.withUniqueVacationDays
import de.solvex.plansync.data.WorkTimeRule
import de.solvex.plansync.data.GermanHolidays
import de.solvex.plansync.data.PlanSyncCompany
import de.solvex.plansync.util.Holidays
import de.solvex.plansync.util.PlanSyncTime
import de.solvex.plansync.util.VacationMath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth


class ShiftViewModel : ViewModel() {
    private val _shifts = MutableStateFlow<List<Shift>>(emptyList())
    val shifts: StateFlow<List<Shift>> = _shifts.asStateFlow()

    private val _currentMonth = MutableStateFlow(YearMonth.now())
    val currentMonth: StateFlow<YearMonth> = _currentMonth.asStateFlow()

    private val _currentUserName = MutableStateFlow("Unbekannt")
    val currentUserName: StateFlow<String> = _currentUserName.asStateFlow()

    private val _currentUserCompany = MutableStateFlow("DB Sicherheit")
    val currentUserCompany: StateFlow<String> = _currentUserCompany.asStateFlow()

    private val _currentUserWeeklyHours = MutableStateFlow(40.0)
    val currentUserWeeklyHours: StateFlow<Double> = _currentUserWeeklyHours.asStateFlow()

    private val _currentUserWorkingDays = MutableStateFlow(5)
    val currentUserWorkingDays: StateFlow<Int> = _currentUserWorkingDays.asStateFlow()

    private val _vacationDaysAnnual = MutableStateFlow(30.0)
    val vacationDaysAnnual: StateFlow<Double> = _vacationDaysAnnual.asStateFlow()

    private val _vacationDaysCarryover = MutableStateFlow(0.0)
    val vacationDaysCarryover: StateFlow<Double> = _vacationDaysCarryover.asStateFlow()

    private val _vacationDaysTakenBeforePlanSync = MutableStateFlow(0.0)
    val vacationDaysTakenBeforePlanSync: StateFlow<Double> = _vacationDaysTakenBeforePlanSync.asStateFlow()

    private val _currentUserState = MutableStateFlow("Berlin")
    val currentUserState: StateFlow<String> = _currentUserState.asStateFlow()

    private val _workTimeRules = MutableStateFlow<List<WorkTimeRule>>(emptyList())
    val workTimeRules: StateFlow<List<WorkTimeRule>> = _workTimeRules.asStateFlow()
    private val _companyLogo = MutableStateFlow("")
    val companyLogo: StateFlow<String> = _companyLogo.asStateFlow()
    fun workRule(date: LocalDate) = summary().workRule(date)
    fun shiftHours(shift: Shift) = summary().shiftHours(shift)

    private val _holidays = MutableStateFlow<Map<LocalDate, String>>(emptyMap())
    val holidays: StateFlow<Map<LocalDate, String>> = _holidays.asStateFlow()

    private val _syncGroupId = MutableStateFlow<String?>(null)
    val syncGroupId: StateFlow<String?> = _syncGroupId.asStateFlow()

    private val _incomingRequest = MutableStateFlow<Map<String, String>?>(null)
    val incomingRequest: StateFlow<Map<String, String>?> = _incomingRequest.asStateFlow()

    private val _mySyncCode = MutableStateFlow("------")
    val mySyncCode: StateFlow<String> = _mySyncCode.asStateFlow()

    private val _themeColor = MutableStateFlow(de.solvex.plansync.ui.theme.ThemeCyan)
    val themeColor: StateFlow<androidx.compose.ui.graphics.Color> = _themeColor.asStateFlow()

    private val _themeName = MutableStateFlow("cyan")
    val themeName: StateFlow<String> = _themeName.asStateFlow()

    private val _isDarkMode = MutableStateFlow<Boolean?>(null)
    val isDarkMode: StateFlow<Boolean?> = _isDarkMode.asStateFlow()

    private val _syncConnectionState = MutableStateFlow(SyncConnectionState.CONNECTING)
    val syncConnectionState: StateFlow<SyncConnectionState> = _syncConnectionState.asStateFlow()

    private val _syncCodeState = MutableStateFlow(SyncCodeState.LOADING)
    val syncCodeState: StateFlow<SyncCodeState> = _syncCodeState.asStateFlow()

    private val _lastStatusMessage = MutableStateFlow<String?>(null)
    val lastStatusMessage: StateFlow<String?> = _lastStatusMessage.asStateFlow()

    private val _wearPairingCode = MutableStateFlow<String?>(null)
    val wearPairingCode: StateFlow<String?> = _wearPairingCode.asStateFlow()

    private val _isSyncCodeVisible = MutableStateFlow(false)
    val isSyncCodeVisible: StateFlow<Boolean> = _isSyncCodeVisible.asStateFlow()

    private val _isWearLinked = MutableStateFlow(false)
    val isWearLinked: StateFlow<Boolean> = _isWearLinked.asStateFlow()

    private val auth = de.solvex.plansync.repository.AuthRepository()
    private val profiles = de.solvex.plansync.repository.ProfileRepository()
    private val partners = de.solvex.plansync.repository.PartnerRepository()
    private val schedules = de.solvex.plansync.repository.ScheduleRepository()
    private val wearPairing = de.solvex.plansync.repository.WearPairingRepository()
    private var activeUserId: String? = null
    private var accountGeneration = 0L
    private var profileStop: (() -> Unit)? = null
    private var incomingStop: (() -> Unit)? = null
    private var acceptedStop: (() -> Unit)? = null
    private var shiftsStop: (() -> Unit)? = null
    private var observedScheduleGroupId: String? = null
    private var codePending = false

    init {
        checkAndFetchHolidays()
        viewModelScope.launch { auth.session.collect { startForCurrentUser() } }
    }

    private fun current(uid: String, generation: Long) = activeUserId == uid && auth.currentUid == uid && accountGeneration == generation

    fun startForCurrentUser() {
        val uid = auth.currentUid
        if (activeUserId == uid && profileStop != null) return
        clearAccountListeners()
        resetAccountState()
        activeUserId = uid
        if (uid == null) return
        val generation = accountGeneration
        profiles.synchronizePushToken(uid)
        profileStop = profiles.observe(uid, { profile ->
            if (current(uid, generation)) {
                if (profile == null) reportError("Profil wurde nicht gefunden.") else applyProfile(profile)
            }
        }, { if (current(uid, generation)) reportError("Profil konnte nicht synchronisiert werden.") })
        incomingStop = partners.observeIncoming(uid, { if (current(uid, generation)) _incomingRequest.value = it },
            { if (current(uid, generation)) reportError("Sync-Anfragen konnten nicht geladen werden.") })
        acceptedStop = partners.observeAccepted(uid) { if (current(uid, generation)) reportError(it) }
    }

    private fun applyProfile(profile: de.solvex.plansync.domain.AccountProfile) {
        _syncConnectionState.value = SyncConnectionState.LIVE
        _currentUserName.value = profile.name
        _currentUserCompany.value = profile.company
        _currentUserWeeklyHours.value = profile.weeklyHours
        _currentUserWorkingDays.value = profile.workingDays
        _vacationDaysAnnual.value = profile.vacationAnnual.wholeVacationDays()
        _vacationDaysCarryover.value = profile.vacationCarryover.wholeVacationDays()
        _vacationDaysTakenBeforePlanSync.value = profile.vacationTaken.wholeVacationDays()
            .coerceIn(0.0, getMaxVacationDaysTakenBeforePlanSync())
        _currentUserState.value = profile.state
        _workTimeRules.value = profile.workRules
        _companyLogo.value = profile.companyLogo
        _isDarkMode.value = profile.darkMode
        _isWearLinked.value = profile.wearLinked
        applyThemeColor(profile.themeName)
        checkAndFetchHolidays()
        _syncGroupId.value = profile.groupId
        auth.currentUid?.let { observeShifts(profile.groupId, it) }
        if (partners.validCode(profile.syncCode)) {
            _mySyncCode.value = profile.syncCode!!
            _syncCodeState.value = SyncCodeState.ACTIVE
        }
        if (!codePending) updateCode(false, profile.syncCode)
    }

    private fun observeShifts(groupId: String?, uid: String) {
        val key = groupId ?: uid
        if (observedScheduleGroupId == key && shiftsStop != null) return
        shiftsStop?.invoke()
        observedScheduleGroupId = key
        _shifts.value = emptyList()
        val generation = accountGeneration
        shiftsStop = schedules.observe(groupId, uid, { shifts, fromCache ->
            if (current(uid, generation) && observedScheduleGroupId == key) {
                _shifts.value = shifts
                _syncConnectionState.value = if (fromCache) SyncConnectionState.LOCAL else SyncConnectionState.LIVE
            }
        }, { if (current(uid, generation) && observedScheduleGroupId == key) reportError(it) })
    }

    private fun clearAccountListeners() {
        ++accountGeneration
        profileStop?.invoke(); incomingStop?.invoke(); acceptedStop?.invoke(); shiftsStop?.invoke()
        profileStop = null; incomingStop = null; acceptedStop = null; shiftsStop = null
        observedScheduleGroupId = null
        codePending = false
    }

    private fun resetAccountState() {
        _shifts.value = emptyList()
        _currentMonth.value = YearMonth.now()
        _currentUserName.value = "Unbekannt"
        _currentUserCompany.value = "DB Sicherheit"
        _currentUserWeeklyHours.value = 40.0
        _currentUserWorkingDays.value = 5
        _vacationDaysAnnual.value = 30.0
        _vacationDaysCarryover.value = 0.0
        _vacationDaysTakenBeforePlanSync.value = 0.0
        _currentUserState.value = "Berlin"
        _workTimeRules.value = emptyList()
        _companyLogo.value = ""
        _holidays.value = emptyMap()
        _syncGroupId.value = null
        _incomingRequest.value = null
        _mySyncCode.value = "------"
        _themeColor.value = de.solvex.plansync.ui.theme.ThemeCyan
        _themeName.value = "cyan"
        _isDarkMode.value = null
        _syncConnectionState.value = SyncConnectionState.CONNECTING
        _syncCodeState.value = SyncCodeState.LOADING
        _lastStatusMessage.value = null
        _wearPairingCode.value = null
        _isSyncCodeVisible.value = false
        _isWearLinked.value = false
    }

    override fun onCleared() { clearAccountListeners(); auth.close() }

    fun acceptLinkRequest(onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        val uid = auth.currentUid ?: return
        val request = _incomingRequest.value ?: return
        val generation = accountGeneration
        partners.accept(uid, _currentUserName.value, _currentUserCompany.value, request) { ok, message ->
            if (current(uid, generation)) onResult(ok, message)
        }
    }

    fun declineLinkRequest() {
        val uid = auth.currentUid ?: return
        partners.decline(uid) { if (auth.currentUid == uid) reportError("Anfrage konnte nicht abgelehnt werden.") }
    }

    fun saveProfile(name: String, hours: Double, days: Int, state: String, company: String,
        annual: Double, carry: Double, taken: Double, rule: WorkTimeRule?, logo: String, onResult: (String) -> Unit) {
        val uid = auth.currentUid ?: return
        val generation = accountGeneration
        profiles.save(uid, name, hours, days, state, company, annual, carry, taken, rule, logo) {
            if (current(uid, generation)) onResult(it)
        }
    }

    fun linkWithPartner(partnerCode: String, onResult: (Boolean, String) -> Unit) {
        val uid = auth.currentUid ?: return
        val generation = accountGeneration
        partners.request(uid, _currentUserName.value, _currentUserCompany.value, partnerCode) { ok, message ->
            if (current(uid, generation)) onResult(ok, message)
        }
    }

    fun showSyncCode() {
        _isSyncCodeVisible.value = true
        val generation = accountGeneration
        viewModelScope.launch {
            kotlinx.coroutines.delay(2 * 60 * 1000)
            if (generation == accountGeneration) _isSyncCodeVisible.value = false
        }
    }

    private fun updateCode(replace: Boolean, existing: String? = _mySyncCode.value) {
        val uid = auth.currentUid ?: return
        if (codePending) return
        codePending = true
        val generation = accountGeneration
        _syncCodeState.value = SyncCodeState.REFRESHING
        partners.code(uid, _currentUserName.value, _currentUserCompany.value, existing, replace) { code ->
            if (current(uid, generation)) {
                codePending = false
                if (code == null) {
                    _syncCodeState.value = SyncCodeState.ERROR
                    reportError("Code konnte nicht geprüft oder erneuert werden.")
                } else {
                    _mySyncCode.value = code
                    _syncCodeState.value = SyncCodeState.ACTIVE
                    if (replace) showSyncCode()
                }
            }
        }
    }
    fun refreshSyncCode() = updateCode(true)

    fun createWearPairingCode() {
        val uid = auth.currentUid ?: return
        val generation = accountGeneration
        _lastStatusMessage.value = "Wear-Code wird erstellt…"
        wearPairing.create(viewModelScope) { code, error ->
            if (current(uid, generation)) {
                if (error != null) reportError(error) else {
                    _wearPairingCode.value = code
                    _lastStatusMessage.value = "Wear-Code erstellt."
                    viewModelScope.launch {
                        kotlinx.coroutines.delay(10 * 60 * 1000)
                        if (current(uid, generation) && _wearPairingCode.value == code) _wearPairingCode.value = null
                    }
                }
            }
        }
    }

    fun unlinkWear() {
        val uid = auth.currentUid ?: return
        profiles.update(uid, mapOf("wearLinked" to false),
            { if (auth.currentUid == uid) _lastStatusMessage.value = "Watch erfolgreich entkoppelt." },
            { if (auth.currentUid == uid) reportError("Entkoppeln fehlgeschlagen.") })
    }

    fun unlinkPartner() {
        val uid = auth.currentUid ?: return
        profiles.update(uid, mapOf("syncGroupId" to null),
            { if (auth.currentUid == uid) { _syncGroupId.value = null; observeShifts(null, uid) } },
            { if (auth.currentUid == uid) reportError("Partner konnte nicht getrennt werden.") })
    }

    fun setThemeColor(name: String) {
        val uid = auth.currentUid ?: return
        applyThemeColor(name)
        profiles.update(uid, mapOf("themeColor" to name), error = { if (auth.currentUid == uid) reportError("Farbe konnte nicht gespeichert werden.") })
    }

    fun setDarkMode(enabled: Boolean?) {
        val uid = auth.currentUid ?: return
        _isDarkMode.value = enabled
        profiles.update(uid, mapOf("isDarkMode" to enabled), error = { if (auth.currentUid == uid) reportError("Darstellung konnte nicht gespeichert werden.") })
    }

    fun addShift(shift: Shift) {
        val uid = auth.currentUid ?: return
        if (shift.type == ShiftType.VACATION && !hasVacationCapacity(setOf(shift.startTime.toLocalDate()))) {
            reportError("Urlaub überschreitet dein verfügbares Kontingent."); return
        }
        val finalShift = shift.copy(userId = uid, userName = _currentUserName.value, company = _currentUserCompany.value,
            syncGroupId = _syncGroupId.value ?: uid, notificationBatchId = java.util.UUID.randomUUID().toString())
        schedules.save(finalShift) { if (auth.currentUid == uid) reportError("Schicht konnte nicht gespeichert werden.") }
    }

    fun addShiftsInRange(template: Shift, startDate: LocalDate, endDate: LocalDate, skipWeekends: Boolean = false) {
        val uid = auth.currentUid ?: return
        val dates = generateSequence(startDate) { it.plusDays(1) }.takeWhile { !it.isAfter(endDate) }
            .filter { !skipWeekends || it.dayOfWeek.value < 6 }.toList()
        if (template.type == ShiftType.VACATION && !hasVacationCapacity(dates.toSet())) {
            reportError("Urlaub überschreitet dein verfügbares Kontingent."); return
        }
        val batchId = java.util.UUID.randomUUID().toString()
        val offset = java.time.temporal.ChronoUnit.DAYS.between(template.startTime.toLocalDate(), template.endTime.toLocalDate())
        val shifts = dates.map { day -> template.copy(id = java.util.UUID.randomUUID().toString(), userId = uid,
            userName = _currentUserName.value, company = _currentUserCompany.value, syncGroupId = _syncGroupId.value ?: uid,
            startTimeEpoch = PlanSyncTime.toEpochSeconds(day.atTime(template.startTime.toLocalTime())),
            endTimeEpoch = PlanSyncTime.toEpochSeconds(day.plusDays(offset).atTime(template.endTime.toLocalTime())), notificationBatchId = batchId) }
        schedules.saveRange(shifts) { if (auth.currentUid == uid) reportError("Schichten konnten nicht gespeichert werden. Bitte höchstens 500 Tage auf einmal wählen.") }
    }

    fun deleteShift(shiftId: String) {
        val uid = auth.currentUid ?: return
        schedules.delete(uid, _syncGroupId.value ?: uid, shiftId) { if (auth.currentUid == uid) reportError("Schicht konnte nicht gelöscht werden.") }
    }

    fun deleteShiftsInRange(startDate: LocalDate, endDate: LocalDate) {
        val uid = auth.currentUid ?: return
        schedules.deleteRange(uid, _syncGroupId.value ?: uid, startDate, endDate) { if (auth.currentUid == uid) reportError("Bereich konnte nicht gelöscht werden.") }
    }

    private fun applyThemeColor(name: String) {
        val color = when(name) {
            "orange" -> de.solvex.plansync.ui.theme.ThemeOrange
            "slate" -> de.solvex.plansync.ui.theme.ThemeSlate
            "onyx" -> de.solvex.plansync.ui.theme.ThemeOnyx
            "darkGreen" -> de.solvex.plansync.ui.theme.ThemeDarkGreen
            "anthracite" -> de.solvex.plansync.ui.theme.ThemeAnthracite
            "taupe" -> de.solvex.plansync.ui.theme.ThemeTaupe
            else -> de.solvex.plansync.ui.theme.ThemeCyan
        }
        _themeName.value = name
        _themeColor.value = color
    }

    private fun reportError(message: String) {
        _syncConnectionState.value = SyncConnectionState.ERROR
        _lastStatusMessage.value = message
    }

    fun clearStatusMessage() {
        _lastStatusMessage.value = null
    }

    fun nextMonth() { _currentMonth.value = _currentMonth.value.plusMonths(1) }
    fun previousMonth() { _currentMonth.value = _currentMonth.value.minusMonths(1) }
    fun setMonth(month: YearMonth) { _currentMonth.value = month }
    fun getCurrentUserId(): String = auth.currentUid ?: "unknown"

    private fun summary() = de.solvex.plansync.domain.ScheduleSummary(_shifts.value, getCurrentUserId(),
        de.solvex.plansync.domain.AccountProfile(company = _currentUserCompany.value, weeklyHours = _currentUserWeeklyHours.value,
            workingDays = _currentUserWorkingDays.value, state = _currentUserState.value, workRules = _workTimeRules.value,
            vacationAnnual = _vacationDaysAnnual.value, vacationCarryover = _vacationDaysCarryover.value,
            vacationTaken = _vacationDaysTakenBeforePlanSync.value))
    fun getWorkedHoursSoFar(month: YearMonth) = summary().getWorkedHoursSoFar(month)
    fun getTotalHoursForMonth(month: YearMonth) = summary().getTotalHoursForMonth(month)
    fun getAvailableShiftsForCompany(company: String) = summary().getAvailableShiftsForCompany(company)
    fun getMonthlyTargetHours(month: YearMonth, weeklyHours: Double, workingDays: Int, company: String) =
        summary().getMonthlyTargetHours(month, weeklyHours, workingDays, company)
    fun getVacationSummary(year: Int = LocalDate.now().year) = summary().getVacationSummary(year)
    fun getAdditionalShiftSummary(month: YearMonth = _currentMonth.value) = summary().getAdditionalShiftSummary(month)
    fun getMaxVacationDaysTakenBeforePlanSync(annual: Double = _vacationDaysAnnual.value,
        carryover: Double = _vacationDaysCarryover.value, untilDate: LocalDate? = null) =
        summary().getMaxVacationDaysTakenBeforePlanSync(annual, carryover, untilDate)
    private fun hasVacationCapacity(dates: Set<LocalDate>) = summary().hasVacationCapacity(dates)

    private fun checkAndFetchHolidays() {
        val currentYear = LocalDate.now().year
        _holidays.value = if (PlanSyncCompany.isFlexible(_currentUserCompany.value)) ((currentYear - 1)..(currentYear + 2)).flatMap { year ->
            (1..12).flatMap { month ->
                val rule = workRule(LocalDate.of(year, month, 1))
                GermanHolidays.dates(year, rule.state, rule.regionalHolidays).filterKeys { it.monthValue == month }.entries
            }
        }.associate { it.key to it.value } else Holidays.berlin((currentYear - 1)..(currentYear + 2))
    }
}

private fun Double.wholeVacationDays(): Double = VacationMath.wholeDays(this)
