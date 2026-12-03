package de.solvex.plansync.domain

import de.solvex.plansync.data.WorkTimeRule

/** Profilwerte ohne Abhängigkeit auf Firestore-Snapshots. */
data class AccountProfile(
    val name: String = "Ich", val company: String = "DB Sicherheit",
    val weeklyHours: Double = 40.0, val workingDays: Int = 5, val state: String = "Berlin",
    val vacationAnnual: Double = 30.0, val vacationCarryover: Double = 0.0, val vacationTaken: Double = 0.0,
    val workRules: List<WorkTimeRule> = emptyList(), val companyLogo: String = "",
    val themeName: String = "cyan", val darkMode: Boolean? = null,
    val wearLinked: Boolean = false, val groupId: String? = null, val syncCode: String? = null,
)
