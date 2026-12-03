package de.solvex.plansync.data

import kotlinx.coroutines.flow.StateFlow

/** Daten und Kopplung der Uhr ohne Activity- oder ViewModel-Abhängigkeit. */
interface WearPlanSource {
    val state: StateFlow<WearPlanState>
    fun loadSchedule(force: Boolean = false)
    fun redeemPairingCode(code: String)
    fun unlink()
    fun close()
}
