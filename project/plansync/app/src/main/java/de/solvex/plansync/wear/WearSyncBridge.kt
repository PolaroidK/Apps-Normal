package de.solvex.plansync.wear

import android.content.Context
import de.solvex.plansync.data.Shift
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object WearSyncBridge {
    private const val SESSION_PATH = "/plansync/session"
    private val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun clearSnapshot(context: Context) {
        val request = PutDataMapRequest.create(SESSION_PATH).apply {
            dataMap.putString("uid", "")
            dataMap.putInt("shiftCount", 0)
            dataMap.putLong("updatedAt", System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()
        Wearable.getDataClient(context).putDataItem(request)
    }

    fun publishScheduleSnapshot(
        context: Context,
        uid: String,
        groupId: String,
        userName: String,
        company: String,
        themeName: String,
        shifts: List<Shift>
    ) {
        if (uid.isBlank() || uid == "unknown" || groupId.isBlank()) return

        val today = LocalDate.now()
        val ownUpcomingShifts = shifts
            .filter { it.userId == uid && !it.startTime.toLocalDate().isBefore(today) }
            .sortedBy { it.startTimeEpoch }
        val partnerUpcomingShifts = shifts
            .filter { it.userId != uid && !it.startTime.toLocalDate().isBefore(today) }
            .sortedBy { it.startTimeEpoch }
        val upcomingShifts = shifts
            .filter { !it.startTime.toLocalDate().isBefore(today.minusDays(14)) }
            .sortedBy { it.startTimeEpoch }
            .take(100)

        val todayShift = ownUpcomingShifts.firstOrNull { it.startTime.toLocalDate() == today }
        val nextShift = ownUpcomingShifts.firstOrNull { it.startTime.toLocalDate().isAfter(today) }
        val partnerTodayShift = partnerUpcomingShifts.firstOrNull { it.startTime.toLocalDate() == today }
        val partnerNextShift = partnerUpcomingShifts.firstOrNull { it.startTime.toLocalDate().isAfter(today) }
        val partnerName = partnerUpcomingShifts.firstOrNull()?.userName.orEmpty()

        val request = PutDataMapRequest.create(SESSION_PATH).apply {
            dataMap.putString("uid", uid)
            dataMap.putString("groupId", groupId)
            dataMap.putString("userName", userName.ifBlank { "Ich" })
            dataMap.putString("partnerName", partnerName.ifBlank { "Partner" })
            dataMap.putString("company", company.ifBlank { "PlanSync" })
            dataMap.putString("themeName", themeName.ifBlank { "orange" })
            dataMap.putLong("updatedAt", System.currentTimeMillis())
            putShift("today", todayShift)
            putShift("next", nextShift)
            putShift("partnerToday", partnerTodayShift)
            putShift("partnerNext", partnerNextShift)
            dataMap.putInt("shiftCount", upcomingShifts.size)
            upcomingShifts.forEachIndexed { index, shift ->
                putShift("shift$index", shift)
            }
        }.asPutDataRequest().setUrgent()

        Wearable.getDataClient(context).putDataItem(request)
    }

    private fun PutDataMapRequest.putShift(prefix: String, shift: Shift?) {
        if (shift == null) {
            dataMap.putBoolean("${prefix}Available", false)
            return
        }

        dataMap.putBoolean("${prefix}Available", true)
        dataMap.putString("${prefix}Id", shift.id)
        dataMap.putString("${prefix}UserId", shift.userId)
        dataMap.putString("${prefix}Type", shift.type.name)
        dataMap.putInt("${prefix}BreakMinutes", shift.breakMinutes ?: -1)
        dataMap.putString("${prefix}CustomLabel", shift.customLabel)
        dataMap.putString("${prefix}Date", shift.startTime.toLocalDate().format(dateFormatter))
        dataMap.putLong("${prefix}StartTimeEpoch", shift.startTimeEpoch)
        dataMap.putLong("${prefix}EndTimeEpoch", shift.endTimeEpoch)
        dataMap.putBoolean("${prefix}EmergencyDuty", shift.emergencyDuty)
        dataMap.putBoolean("${prefix}HomeOffice", shift.isHomeOffice)
        dataMap.putString("${prefix}UserName", shift.userName)
        dataMap.putString("${prefix}Company", shift.company)
        dataMap.putString("${prefix}SyncGroupId", shift.syncGroupId)
    }
}
