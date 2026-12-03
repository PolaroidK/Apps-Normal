package de.solvex.plansync.widget

import android.content.Context
import android.content.ComponentName
import android.util.Log
import androidx.core.content.edit
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.google.android.gms.wearable.DataMap
import de.solvex.plansync.data.Shift
import de.solvex.plansync.data.ShiftType
import de.solvex.plansync.tile.MainTileService
import de.solvex.plansync.complication.MainComplicationService
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class WearShiftSnapshot(
    val type: String,
    val startEpoch: Long,
    val endEpoch: Long,
    val homeOffice: Boolean,
    val emergencyDuty: Boolean,
    val dateText: String = ""
) {
    val timeText: String
        get() {
            if (startEpoch <= 0L || endEpoch <= 0L) return ""
            val formatter = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())
            return "${formatter.format(Instant.ofEpochSecond(startEpoch))} - ${formatter.format(Instant.ofEpochSecond(endEpoch))}"
        }
}

object WearSnapshotStore {
    private const val PREFS = "wear_plan_snapshot"

    fun currentOrNextShift(context: Context): WearShiftSnapshot? = read(context).upcoming(true, Instant.now())?.toDisplay()

    fun Shift.toDisplay(): WearShiftSnapshot {
        val start = startTimeEpoch
        
        val dateStr = if (start > 0) {
            val formatter = DateTimeFormatter.ofPattern("dd.MM.").withZone(ZoneId.systemDefault())
            formatter.format(Instant.ofEpochSecond(start))
        } else ""

        return WearShiftSnapshot(
            type = displayLabel,
            startEpoch = start,
            endEpoch = endTimeEpoch,
            homeOffice = isHomeOffice,
            emergencyDuty = emergencyDuty,
            dateText = dateStr
        )
    }

    fun userName(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("userName", "Ich") ?: "Ich"

    fun partnerName(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("partnerName", "Partner") ?: "Partner"

    fun company(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("company", "PlanSync") ?: "PlanSync"

    fun read(context: Context): WearScheduleSnapshot {
        // Ein Map-Abzug verhindert gemischte Werte bei gleichzeitigem Empfang.
        val values = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all
        val shifts = if (values.containsKey("shiftCount")) {
            (0 until ((values["shiftCount"] as? Int) ?: 0).coerceIn(0, 100)).mapNotNull { readShift(values, "shift$it") }
        } else {
            listOf("myToday", "myNext", "partnerToday", "partnerNext").mapNotNull { readShift(values, it) }.distinct()
        }
        return WearScheduleSnapshot(
            uid = values["uid"] as? String ?: "",
            userName = values["userName"] as? String ?: "Ich",
            partnerName = values["partnerName"] as? String ?: "Partner",
            company = values["company"] as? String ?: "PlanSync",
            themeName = values["themeName"] as? String ?: "orange",
            shifts = shifts,
        )
    }

    @Synchronized
    fun save(context: Context, snapshot: WearScheduleSnapshot, source: String = "live", notify: (Context) -> Unit = ::requestUpdates, expectedRevision: Long? = null): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (expectedRevision != null && prefs.getLong("revision", 0) != expectedRevision) return false
        val stored = if (snapshot.uid.isBlank()) WearScheduleSnapshot() else snapshot.copy(
            shifts = snapshot.shifts.take(100).map { it.copy(note = "", notificationBatchId = "", breakManual = null) },
        )
        if (read(context) == stored && prefs.getString("source", null) == source) return false
        val nextRevision = prefs.getLong("revision", 0) + 1
        prefs.edit {
            clear()
            putLong("revision", nextRevision)
            putString("uid", stored.uid)
                .putString("userName", stored.userName)
                .putString("partnerName", stored.partnerName)
                .putString("company", stored.company)
                .putString("themeName", stored.themeName)
                .putString("source", source)
            val shifts = stored.shifts
            putInt("shiftCount", shifts.size)
            shifts.forEachIndexed { index, shift ->
                val prefix = "shift$index"
                putString(prefix + "Id", shift.id)
                    .putString(prefix + "UserId", shift.userId)
                    .putString(prefix + "Type", shift.type.name)
                    .putString(prefix + "CustomLabel", shift.customLabel)
                    .putInt(prefix + "BreakMinutes", shift.breakMinutes ?: -1)
                    .putLong(prefix + "Start", shift.startTimeEpoch)
                    .putLong(prefix + "End", shift.endTimeEpoch)
                    .putString(prefix + "UserName", shift.userName)
                    .putString(prefix + "Company", shift.company)
                    .putString(prefix + "SyncGroupId", shift.syncGroupId)
                    .putBoolean(prefix + "EmergencyDuty", shift.emergencyDuty)
                    .putBoolean(prefix + "HomeOffice", shift.isHomeOffice)
            }
        }
        notify(context)
        return true
    }

    fun clear(context: Context, notify: (Context) -> Unit = ::requestUpdates) = save(context, WearScheduleSnapshot(), notify = notify)

    fun clearPhoneSnapshot(context: Context) {
        if (context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("source", "phone") == "phone") clear(context)
    }

    fun revision(context: Context): Long = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("revision", 0)
    fun isLiveSnapshot(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("source", null) == "live"

    fun applyPhoneSnapshot(context: Context, data: DataMap, authenticatedUid: String? = null, notify: (Context) -> Unit = ::requestUpdates): WearScheduleSnapshot? {
        val uid = data.getString("uid", "").orEmpty()
        if (authenticatedUid != null && uid.isNotBlank() && uid != authenticatedUid) return null
        val shifts = if (data.containsKey("shiftCount")) {
            (0 until data.getInt("shiftCount", 0).coerceIn(0, 100)).mapNotNull { phoneShift(data, "shift$it") }
        } else {
            listOf("today", "next", "partnerToday", "partnerNext").mapNotNull { phoneShift(data, it) }.distinct()
        }
        val snapshot = WearScheduleSnapshot(
            uid, data.getString("userName", "Ich").orEmpty(), data.getString("partnerName", "Partner").orEmpty(),
            data.getString("company", "PlanSync").orEmpty(), data.getString("themeName", "orange").orEmpty(), shifts,
        )
        save(context, snapshot, "phone", notify)
        return if (uid.isBlank()) WearScheduleSnapshot() else snapshot
    }

    private fun readShift(values: Map<String, *>, prefix: String): Shift? {
        val type = (values[prefix + "Type"] as? String)?.let { runCatching { ShiftType.valueOf(it) }.getOrNull() } ?: return null
        return Shift(
            id = values[prefix + "Id"] as? String ?: "", userId = values[prefix + "UserId"] as? String ?: "", type = type,
            customLabel = values[prefix + "CustomLabel"] as? String ?: "", breakMinutes = (values[prefix + "BreakMinutes"] as? Int)?.takeIf { it >= 0 },
            startTimeEpoch = values[prefix + "Start"] as? Long ?: 0, endTimeEpoch = values[prefix + "End"] as? Long ?: 0,
            userName = values[prefix + "UserName"] as? String ?: "", company = values[prefix + "Company"] as? String ?: "",
            syncGroupId = values[prefix + "SyncGroupId"] as? String ?: "", emergencyDuty = values[prefix + "EmergencyDuty"] as? Boolean ?: false,
            isHomeOffice = values[prefix + "HomeOffice"] as? Boolean ?: false,
        )
    }

    private fun phoneShift(data: DataMap, prefix: String): Shift? {
        val type = data.getString(prefix + "Type")?.let { runCatching { ShiftType.valueOf(it) }.getOrNull() } ?: return null
        return Shift(
            id = data.getString(prefix + "Id", "").orEmpty(), userId = data.getString(prefix + "UserId", "").orEmpty(), type = type,
            customLabel = data.getString(prefix + "CustomLabel", "").orEmpty(), breakMinutes = data.getInt(prefix + "BreakMinutes", -1).takeIf { it >= 0 },
            startTimeEpoch = data.getLong(prefix + "StartTimeEpoch", 0), endTimeEpoch = data.getLong(prefix + "EndTimeEpoch", 0),
            userName = data.getString(prefix + "UserName", "").orEmpty(), company = data.getString(prefix + "Company", "").orEmpty(),
            syncGroupId = data.getString(prefix + "SyncGroupId", "").orEmpty(), emergencyDuty = data.getBoolean(prefix + "EmergencyDuty", false),
            isHomeOffice = data.getBoolean(prefix + "HomeOffice", false),
        )
    }

    private fun requestUpdates(context: Context) {
        runCatching { TileService.getUpdater(context).requestUpdate(MainTileService::class.java) }
            .onFailure { Log.w("WearSnapshotStore", "Tile-Aktualisierung konnte nicht angefordert werden.", it) }
        runCatching { ComplicationDataSourceUpdateRequester.create(context, ComponentName(context, MainComplicationService::class.java)).requestUpdateAll() }
            .onFailure { Log.w("WearSnapshotStore", "Komplikationsaktualisierung konnte nicht angefordert werden.", it) }
    }

    /**
     * Beschriftung einer gespeicherten Schichtart. Die Bezeichnungen kommen aus
     * `:core-model` und damit aus dem Vertrag in `project/plansync/contracts/schichtarten.json`; die
     * Uhr führt bewusst keine eigene Liste mehr. Ein unbekannter Wert wird
     * unverändert durchgereicht, damit eine ältere Uhr an einer neuen App nicht
     * mit leerem Feld dasteht.
     */
    fun labelFor(type: String, customLabel: String = "", company: String = "DB Sicherheit"): String {
        val shiftType = runCatching { ShiftType.valueOf(type) }.getOrNull() ?: return type
        return Shift(type = shiftType, customLabel = customLabel, company = company).displayLabel
    }
}
