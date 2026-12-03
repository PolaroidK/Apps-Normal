package de.solvex.plansync.data

import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName
import de.solvex.plansync.util.PlanSyncTime
import java.time.LocalDateTime
import java.time.Duration

data class Shift(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val company: String = "DB Sicherheit",
    val syncGroupId: String = "",
    val type: ShiftType = ShiftType.MORNING,
    val customLabel: String = "",
    val startTimeEpoch: Long = 0,
    val endTimeEpoch: Long = 0,
    val note: String = "",
    val notificationBatchId: String = "",
    val emergencyDuty: Boolean = false,
    val breakMinutes: Int? = null,
    val breakManual: Boolean? = null,
    @get:PropertyName("homeOffice") @set:PropertyName("homeOffice") var isHomeOffice: Boolean = false
) {
    @get:Exclude
    val startTime: LocalDateTime
        get() = PlanSyncTime.fromEpochSeconds(startTimeEpoch)
    
    @get:Exclude
    val endTime: LocalDateTime
        get() = PlanSyncTime.fromEpochSeconds(endTimeEpoch)

    @get:Exclude
    val displayLabel: String
        get() = if ((type == ShiftType.CUSTOM || PlanSyncCompany.isFlexible(company)) && customLabel.isNotBlank()) customLabel else type.labelForCompany(company)

    fun calculateBreakMinutes(targetCompany: String): Int {
        if (PlanSyncCompany.isFlexible(company)) return (breakMinutes ?: 0).coerceAtLeast(0)
        if (company == PlanSyncCompany.BO_SERVICE && breakMinutes != null) return breakMinutes.coerceAtLeast(0)
        if (targetCompany == "DB Sicherheit") return 0
        if (type == ShiftType.SCHOOL) return 0
        
        val totalMinutes = Duration.between(startTime, endTime).toMinutes()
        return when {
            totalMinutes > 540 -> 45
            totalMinutes > 360 -> 30
            else -> 0
        }
    }

    fun calculateDurationHours(targetCompany: String): Double {
        if (type == ShiftType.SCHOOL || type == ShiftType.VACATION || type == ShiftType.SICK) return 8.0
        if (type == ShiftType.FREE) return 0.0
        
        val totalMinutes = Duration.between(startTime, endTime).toMinutes()
        val breakMinutes = calculateBreakMinutes(targetCompany)
        return (totalMinutes - breakMinutes).coerceAtLeast(0) / 60.0
    }

    constructor() : this("", "", "", "DB Sicherheit", "", ShiftType.MORNING, "", 0, 0, "", "", false, null, null, false)
}

/**
 * Schichtarten mit ihrer Kennfarbe als ARGB-Wert.
 *
 * Die Farbe steht bewusst hier und nicht in einer Compose-Palette: Handy und Uhr
 * kennzeichnen dieselbe Schichtart sonst unterschiedlich, sobald eine der beiden
 * Tabellen gepflegt wird und die andere nicht. `core/model` bleibt dabei frei von
 * einer Compose-Abhängigkeit; beide Oberflächen bauen sich aus dem Wert ihr
 * eigenes `Color`.
 */
enum class ShiftType(val label: String, val colorArgb: Long) {
    MORNING("Früh", 0xFFBFDDF5),
    MORNING_2("Früh 2", 0xFFBFDDF5),
    MORNING_3("Früh 3", 0xFFBFDDF5),
    MORNING_4("Früh 4", 0xFFBFDDF5),
    MIDDLE("Mittel", 0xFFB9E3E6),
    MIDDLE_2("Mittel 2", 0xFFB9E3E6),
    LATE("Spät", 0xFFF7D6A6),
    LATE_2("Spät 2", 0xFFF8E7A6),
    LATE_3("Spät 3", 0xFFF8E7A6),
    NIGHT("Nacht", 0xFFC8C3E6),
    DISPO("Dispo", 0xFFD7D0C8),
    EMERGENCY("Notdienst", 0xFFF1B5A7),
    SCHOOL("Berufsschule", 0xFFD9B8DD),
    FREE("Frei", 0xFFE6DED5),
    VACATION("Urlaub", 0xFFBFD8B8),
    SICK("Krank", 0xFFF3C3C0),
    CUSTOM("Eigener Text", 0xFFE6DED5)
}

/**
 * Bestehende IDs bleiben stabil; nur B&O nummeriert die Frühschichten nach
 * Beginn: 06:00 Früh, 06:30 Früh 2, 07:00 Früh 3, 08:00 Früh 4.
 * Die Tabelle steht in project/plansync/contracts/schichtarten.json.
 */
fun ShiftType.labelForCompany(company: String): String = if (company == PlanSyncCompany.BO_SERVICE) {
    when (this) {
        ShiftType.MORNING_4 -> "Früh"
        ShiftType.MORNING_3 -> "Früh 2"
        ShiftType.MORNING -> "Früh 3"
        ShiftType.MORNING_2 -> "Früh 4"
        else -> label
    }
} else label
