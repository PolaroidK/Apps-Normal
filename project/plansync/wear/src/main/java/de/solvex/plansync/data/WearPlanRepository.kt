package de.solvex.plansync.data

import android.content.Context
import android.util.Log
import de.solvex.plansync.data.WorkTimeRule
import de.solvex.plansync.data.Shift
import de.solvex.plansync.widget.WearSnapshotStore
import de.solvex.plansync.widget.WearScheduleSnapshot
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class WearPlanRepository(private val context: Context) : WearPlanSource, DataClient.OnDataChangedListener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var closed = false
    private var queryGeneration = 0L
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private val dataClient = Wearable.getDataClient(context)
    private val _state = MutableStateFlow(WearPlanState())
    override val state: StateFlow<WearPlanState> = _state.asStateFlow()
    private var lastScheduleRefreshMs = 0L
    private var scheduleListener: ListenerRegistration? = null
    private val authListener = FirebaseAuth.AuthStateListener {
        ++queryGeneration
        scheduleListener?.remove()
        scheduleListener = null
        val uid = it.currentUser?.uid
        val snapshot = WearSnapshotStore.read(context)
        if (uid != null && snapshot.uid.isNotBlank() && snapshot.uid != uid) {
            WearSnapshotStore.clear(context)
            _state.value = WearPlanState(isSignedIn = true)
        }
        loadSchedule(force = true)
    }

    init {
        runCatching {
            dataClient.addListener(this)
        }.onFailure { error ->
            Log.w(TAG, "Wear data listener could not be registered.", error)
        }

        auth.addAuthStateListener(authListener)

        restorePhoneSnapshot()
    }

    override fun loadSchedule(force: Boolean) {
        if (closed) return
        val now = System.currentTimeMillis()
        if (!force && now - lastScheduleRefreshMs < 30_000L) return
        lastScheduleRefreshMs = now

        val generation = ++queryGeneration
        scheduleListener?.remove()
        scheduleListener = null
        val uid = auth.currentUser?.uid
        if (uid == null) {
            // Ohne Anmeldung bleibt nur der Stand, den das Handy zuletzt
            // geschickt hat. Das wird benannt, statt es als Live-Abgleich
            // auszugeben.
            _state.value = _state.value.copy(
                isSignedIn = false,
                status = if (_state.value.hasSchedule) STATUS_PHONE else STATUS_UNPAIRED
            )
            return
        }
        // Die Anmeldung steht fest, sobald es eine uid gibt – unabhängig davon,
        // ob der Dienstplan schon fließt. Beim Start ist `currentUser` noch
        // nicht geladen, weshalb der Schnappschuss zunächst „nicht angemeldet“
        // annimmt; hier wird das gerade gezogen. Ohne diese Zeile hinge
        // `isSignedIn` am Firestore-Listener, und die Kopplungskarte erschiene
        // nach jedem Neustart erneut vor einer längst gekoppelten Uhr.
        _state.value = _state.value.copy(isSignedIn = true)
        runCatching {
            db.collection("users").document(uid).get()
                .addOnSuccessListener { profile ->
                    if (closed || generation != queryGeneration || auth.currentUser?.uid != uid) return@addOnSuccessListener
                    val groupId = profile.getString("syncGroupId") ?: uid
                    val name = profile.getString("name") ?: "Ich"
                    val company = profile.getString("company") ?: ""
                    val themeName = profile.getString("themeColor") ?: "orange"
                    _state.value = _state.value.copy(workRules=WorkTimeRule.parse(profile.get("workTimeRules")),
                        baseline=WorkTimeRule(company=company,weeklyHours=profile.getDouble("weeklyHours") ?: 40.0,
                            workingDays=(1..(profile.getLong("workingDaysPerWeek")?.toInt() ?: 5).coerceIn(1,7)).toList()))
                    observeGroupSchedule(groupId, uid, name, company, themeName, generation)
                }
                .addOnFailureListener { error ->
                    if (closed || generation != queryGeneration || auth.currentUser?.uid != uid) return@addOnFailureListener
                    Log.w(TAG, "Wear profile could not be loaded.", error)
                    _state.value = _state.value.copy(status = STATUS_PHONE)
                }
        }.onFailure { error ->
            Log.w(TAG, "Wear schedule loading failed before request.", error)
            _state.value = _state.value.copy(status = STATUS_PHONE)
        }
    }

    /**
     * Meldet die Uhr ab und vermerkt das auch im Konto.
     *
     * Der Vermerk gehört ins Konto, weil das Handy von dort erfährt, ob eine Uhr
     * hängt. Bliebe er stehen, böte das Handy nach einem Entkoppeln auf der Uhr
     * nie wieder einen Kopplungscode an. `firestore.rules` lässt eine
     * Wear-Sitzung genau dieses eine Feld schreiben, und nur in Richtung
     * „getrennt“.
     *
     * Die lokale Abmeldung erfolgt in jedem Fall – auch wenn der Vermerk
     * scheitert, etwa ohne Netz. Sonst bliebe die Uhr an einer Kopplung hängen,
     * die gerade beendet werden sollte.
     */
    override fun unlink() {
        if (closed) return
        val uid = auth.currentUser?.uid
        if (uid == null) {
            finishUnlink()
            return
        }
        val generation = queryGeneration
        _state.value = _state.value.copy(status = STATUS_UNLINKING)
        runCatching {
            db.collection("users").document(uid)
                .set(mapOf("wearLinked" to false, "wearLinkedAt" to null), SetOptions.merge())
                .addOnFailureListener { error ->
                    Log.w(TAG, "Wear unlink could not be recorded on the account.", error)
                }
                .addOnCompleteListener { if (!closed && generation == queryGeneration && auth.currentUser?.uid == uid) finishUnlink() }
        }.onFailure { error ->
            Log.w(TAG, "Wear unlink could not be sent.", error)
            finishUnlink()
        }
    }

    private fun finishUnlink() {
        WearSnapshotStore.clear(context)
        auth.signOut()
        scheduleListener?.remove()
        scheduleListener = null
        WearSnapshotStore.clear(context)
        _state.value = WearPlanState(status = STATUS_UNPAIRED)
    }

    private fun observeGroupSchedule(groupId: String, myUid: String, myName: String, company: String, themeName: String, generation: Long) {
        val today = LocalDate.now()
        val rangeStart = today.minusDays(14).atStartOfDay().atZone(ZoneId.systemDefault()).toEpochSecond()

        scheduleListener?.remove()
        runCatching {
            scheduleListener = db.collectionGroup("schedule")
                .whereEqualTo("syncGroupId", groupId)
                .whereGreaterThanOrEqualTo("startTimeEpoch", rangeStart)
                .orderBy("startTimeEpoch")
                .limit(100)
                .addSnapshotListener { snapshot, error ->
                    if (closed || generation != queryGeneration || auth.currentUser?.uid != myUid) return@addSnapshotListener
                    if (error != null) {
                        Log.w(TAG, "Wear schedule listener returned an error.", error)
                        _state.value = _state.value.copy(status = STATUS_PHONE)
                        return@addSnapshotListener
                    }
                    val shifts = snapshot?.documents.orEmpty()
                        .mapNotNull { document ->
                            runCatching { document.toObject(Shift::class.java) }
                                .onFailure { Log.w(TAG, "Wear shift could not be parsed.", it) }
                                .getOrNull()
                        }
                        .sortedWith(compareBy<Shift> { it.startTimeEpoch }.thenBy { it.userName })
                    val today = LocalDate.now()

                    val myShifts = shifts.filter { it.userId == myUid }
                    val partnerShifts = shifts.filter { it.userId != myUid }

                    WearSnapshotStore.save(context, WearScheduleSnapshot(
                        myUid, myName, partnerShifts.firstOrNull()?.userName ?: "Partner", company, themeName, shifts,
                    ))

                    _state.value = _state.value.copy(
                        allShifts = shifts,
                        myToday = myShifts.firstOrNull { it.startTime.toLocalDate() == today },
                        myNext = myShifts.firstOrNull { it.startTime.toLocalDate().isAfter(today) },
                        partnerToday = partnerShifts.firstOrNull { it.startTime.toLocalDate() == today },
                        partnerNext = partnerShifts.firstOrNull { it.startTime.toLocalDate().isAfter(today) },
                        myUid = myUid,
                        profileName = myName,
                        partnerName = partnerShifts.firstOrNull()?.userName ?: "Partner",
                        company = company,
                        themeName = themeName,
                        status = STATUS_LIVE,
                        isSignedIn = true,
                        hasSchedule = shifts.isNotEmpty() || _state.value.hasSchedule
                    )
                }
        }.onFailure { error ->
            Log.w(TAG, "Wear schedule listener could not be started.", error)
            _state.value = _state.value.copy(status = STATUS_PHONE)
        }
    }

    override fun redeemPairingCode(code: String) {
        if (closed) return
        val safeCode = code.trim()
        if (safeCode.length != PAIRING_CODE_LENGTH || !safeCode.all { it.isDigit() }) return
        _state.value = _state.value.copy(status = STATUS_PAIRING, pairingError = null)
        val generation = queryGeneration
        scope.launch(Dispatchers.IO) {
            runCatching {
                WearPairingService.redeem(safeCode)
            }.onSuccess { token ->
                if (closed || generation != queryGeneration) return@onSuccess
                auth.signInWithCustomToken(token).addOnSuccessListener {
                    _state.value = _state.value.copy(isSignedIn = true, status = STATUS_LIVE)
                    loadSchedule(force = true)
                }.addOnFailureListener { error ->
                    Log.w(TAG, "Wear pairing sign-in failed.", error)
                    _state.value = _state.value.copy(status = STATUS_UNPAIRED, pairingError = "Anmeldung fehlgeschlagen.")
                }
            }.onFailure { error ->
                if (closed || generation != queryGeneration) return@onFailure
                Log.w(TAG, "Wear pairing failed.", error)
                val message = when {
                    error is WearPairingRejectedException && error.statusCode == 429 -> "Zu viele Versuche. Später erneut."
                    error is WearPairingRejectedException && error.statusCode == 404 -> "Code ungültig."
                    error is WearPairingRejectedException -> "Kopplung gerade nicht möglich."
                    else -> "Keine Verbindung."
                }
                _state.value = _state.value.copy(
                    status = if (_state.value.hasSchedule) STATUS_PHONE else STATUS_UNPAIRED,
                    pairingError = message
                )
            }
        }
    }

    override fun onDataChanged(events: DataEventBuffer) {
        if (closed) return
        events.forEach { event ->
            if (event.dataItem.uri.path == "/plansync/session" && event.type == DataEvent.TYPE_DELETED) {
                WearSnapshotStore.clearPhoneSnapshot(context)
                restorePhoneSnapshot()
            }
            if (event.type == DataEvent.TYPE_CHANGED && event.dataItem.uri.path == "/plansync/session") {
                val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                applyPhoneSnapshot(dataMap)
            }
        }
    }

    private fun restorePhoneSnapshot() {
        showPhoneSnapshot(WearSnapshotStore.read(context))
    }

    private fun applyPhoneSnapshot(dataMap: DataMap) {
        val snapshot = WearSnapshotStore.applyPhoneSnapshot(context, dataMap, auth.currentUser?.uid) ?: return
        showPhoneSnapshot(snapshot)
    }

    private fun showPhoneSnapshot(snapshot: WearScheduleSnapshot) {
        val today = LocalDate.now()
        val own = snapshot.shifts.filter { it.userId == snapshot.uid }.sortedBy { it.startTimeEpoch }
        val partner = snapshot.shifts.filter { it.userId != snapshot.uid }.sortedBy { it.startTimeEpoch }
        _state.value = _state.value.copy(
            allShifts = snapshot.shifts,
            myUid = snapshot.uid,
            myToday = own.firstOrNull { it.startTime.toLocalDate() == today },
            myNext = own.firstOrNull { it.startTime.toLocalDate().isAfter(today) },
            partnerToday = partner.firstOrNull { it.startTime.toLocalDate() == today },
            partnerNext = partner.firstOrNull { it.startTime.toLocalDate().isAfter(today) },
            profileName = snapshot.userName,
            partnerName = snapshot.partnerName,
            company = snapshot.company,
            themeName = snapshot.themeName,
            status = if (auth.currentUser != null) STATUS_LIVE else if (snapshot.uid.isBlank()) STATUS_UNPAIRED else STATUS_PHONE,
            isSignedIn = auth.currentUser != null,
            hasSchedule = snapshot.uid.isNotBlank(),
        )
    }

    override fun close() {
        if (closed) return
        closed = true
        ++queryGeneration
        scope.cancel()
        scheduleListener?.remove()
        auth.removeAuthStateListener(authListener)
        runCatching {
            dataClient.removeListener(this)
        }.onFailure { error ->
            Log.w(TAG, "Wear data listener could not be removed.", error)
        }
    }

    private companion object {
        const val TAG = "WearPlanViewModel"
    }
}
