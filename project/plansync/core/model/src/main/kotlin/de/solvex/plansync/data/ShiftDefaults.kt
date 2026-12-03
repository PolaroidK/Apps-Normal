package de.solvex.plansync.data

import java.time.LocalTime

/**
 * Die von PlanSync unterstützten Unternehmen. Der gespeicherte Wert steht so in
 * Firestore (`company`) und ist Teil des Vertrags aus `project/plansync/docs/DATENFORMAT.md`.
 */
object PlanSyncCompany {
    const val DB_SICHERHEIT = "DB Sicherheit"
    const val BO_SERVICE = "B&O Service"

    const val OTHER = "Andere Firma"
    val all: List<String> = listOf(DB_SICHERHEIT, BO_SERVICE, OTHER)

    fun isFlexible(company: String): Boolean = company != DB_SICHERHEIT && company != BO_SERVICE
    fun isValidCustomName(name: String): Boolean = name.trim().isNotEmpty() && name.trim().length <= 60 &&
        all.none { it.equals(name.trim(), ignoreCase = true) }
}

/** Vorbelegte Anfangs- und Endzeit einer Schichtart. */
data class ShiftTimeDefault(val start: LocalTime, val end: LocalTime)

/**
 * Vorbelegung der Zeiten im Eingabedialog, je Unternehmen und Schichtart.
 *
 * Bewusst außerhalb der Oberfläche, damit die Zeiten geprüft werden können und
 * nicht in einem Composable stehen. Schichtarten ohne Eintrag behalten die
 * zuletzt eingestellte Zeit; das ist so gewollt.
 */
object ShiftDefaults {

    private val ganztags = ShiftTimeDefault(LocalTime.MIDNIGHT, LocalTime.MIDNIGHT)

    private val dbSicherheit: Map<ShiftType, ShiftTimeDefault> = mapOf(
        ShiftType.MORNING to zeiten(6, 0, 14, 0),
        ShiftType.LATE to zeiten(13, 30, 21, 30),
        ShiftType.NIGHT to zeiten(20, 30, 6, 30),
        ShiftType.SCHOOL to zeiten(8, 0, 15, 20),
        ShiftType.SICK to ganztags,
        ShiftType.VACATION to ganztags,
        ShiftType.FREE to ganztags
    )

    private val boService: Map<ShiftType, ShiftTimeDefault> = mapOf(
        ShiftType.MORNING_4 to zeiten(6, 0, 14, 30),
        ShiftType.MORNING_3 to zeiten(6, 30, 15, 0),
        ShiftType.MORNING to zeiten(7, 0, 15, 30),
        ShiftType.MORNING_2 to zeiten(8, 0, 16, 30),
        ShiftType.MIDDLE to zeiten(9, 30, 18, 0),
        ShiftType.MIDDLE_2 to zeiten(10, 30, 19, 0),
        ShiftType.LATE to zeiten(11, 30, 20, 0),
        ShiftType.LATE_2 to zeiten(14, 0, 22, 30),
        ShiftType.LATE_3 to zeiten(14, 30, 23, 0),
        ShiftType.EMERGENCY to ganztags,
        ShiftType.SICK to ganztags,
        ShiftType.VACATION to ganztags,
        ShiftType.FREE to ganztags
    )

    /** Vorbelegung oder `null`, wenn die Schichtart für dieses Unternehmen keine hat. */
    fun forCompany(company: String, type: ShiftType): ShiftTimeDefault? =
        forCompany(company)[type]

    fun forCompany(company: String): Map<ShiftType, ShiftTimeDefault> =
        when (company) {
            PlanSyncCompany.DB_SICHERHEIT -> dbSicherheit
            PlanSyncCompany.BO_SERVICE -> boService
            else -> mapOf(ShiftType.FREE to ganztags, ShiftType.VACATION to ganztags, ShiftType.SICK to ganztags)
        }

    private fun zeiten(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) =
        ShiftTimeDefault(LocalTime.of(startHour, startMinute), LocalTime.of(endHour, endMinute))
}

/** Vorbelegung im Editor; gespeicherte individuelle Pausen haben Vorrang. */
object ShiftBreakDefaults {
    fun minutes(company: String, durationMinutes: Long): Int = when {
        company == PlanSyncCompany.DB_SICHERHEIT -> 0
        durationMinutes > 540 -> 45
        durationMinutes > 360 -> 30
        else -> 0
    }
}
