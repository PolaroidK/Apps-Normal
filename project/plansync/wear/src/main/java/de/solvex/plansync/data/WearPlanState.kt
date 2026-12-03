package de.solvex.plansync.data

import de.solvex.plansync.data.WorkTimeRule
import de.solvex.plansync.data.Shift

data class WearPlanState(
    val myToday: Shift? = null,
    val myNext: Shift? = null,
    val partnerToday: Shift? = null,
    val partnerNext: Shift? = null,
    val allShifts: List<Shift> = emptyList(),
    val myUid: String = "",
    val profileName: String = "",
    val partnerName: String = "",
    val company: String = "",
    val workRules: List<WorkTimeRule> = emptyList(),
    val baseline: WorkTimeRule = WorkTimeRule(),
    val themeName: String = "orange",
    val status: String = "Lade...",
    /**
     * Wahr, sobald die Uhr eine eigene Firebase-Anmeldung hat und den Plan
     * deshalb selbst live mitlesen kann.
     *
     * Bewusst getrennt von [hasSchedule]: Ein Snapshot vom Handy füllt zwar die
     * Ansicht, ersetzt aber keine Anmeldung. Wer beides gleichsetzt, verbirgt
     * die Kopplungskarte vor einer Uhr, die gar nicht angemeldet ist – und
     * damit die einzige Möglichkeit, den Live-Abgleich einzuschalten.
     */
    val isSignedIn: Boolean = false,
    /** Wahr, sobald Schichten vorliegen – gleich ob live oder vom Handy. */
    val hasSchedule: Boolean = false,
    val pairingError: String? = null
)

/** Die Uhr liest den Plan selbst mit; Änderungen erscheinen ohne Umweg. */
internal const val STATUS_LIVE = "Live"

/** Nur der Stand, den das Handy zuletzt herübergereicht hat. */
internal const val STATUS_PHONE = "Vom Handy"

internal const val STATUS_UNPAIRED = "Nicht gekoppelt"

internal const val STATUS_PAIRING = "Kopple…"

internal const val STATUS_UNLINKING = "Entkopple…"


internal const val PAIRING_CODE_LENGTH = 6
