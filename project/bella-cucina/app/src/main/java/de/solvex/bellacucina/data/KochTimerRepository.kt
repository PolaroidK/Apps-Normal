package de.solvex.bellacucina.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/** Ablaufzeit auf einer monotonen Uhr, die auch während des Geräteschlafs weiterläuft. */
data class KochTimerStand(
    val kennung: String,
    val rezeptName: String,
    val restMillis: Long,
    val ablaufMillis: Long? = null,
    val rezeptId: Int? = null,
    val schrittIndex: Int? = null
) {
    val aktiv: Boolean get() = ablaufMillis != null
    fun verbleibend(jetzt: Long): Long = ablaufMillis?.let { (it - jetzt).coerceAtLeast(0) } ?: restMillis
    fun sekunden(jetzt: Long): Long = (verbleibend(jetzt) + 999) / 1000
}

interface TimerSpeicher {
    fun laden(): KochTimerStand?
    fun speichern(stand: KochTimerStand)
}

interface TimerAlarm {
    /** Muss bei fehlender Berechtigung abbrechen, ohne den bestehenden Alarm zu ersetzen. */
    fun planen(stand: KochTimerStand)
    fun abbrechen()
    fun melden(rezeptName: String)
}

/** Ein appweiter Küchentimer. Android besitzt den Alarm, die UI zeigt nur dessen Restzeit. */
class KochTimerRepository(
    private val speicher: TimerSpeicher,
    private val alarm: TimerAlarm,
    private val jetzt: () -> Long
) {
    private val zustand = MutableStateFlow(speicher.laden())
    val stand = zustand.asStateFlow()

    fun sekunden(): Long = zustand.value?.sekunden(jetzt()) ?: 0

    @Synchronized
    fun starten(sekunden: Long, rezeptName: String, rezeptId: Int? = null, schrittIndex: Int? = null) {
        require(sekunden in 1..MAX_SEKUNDEN) { "Bitte eine Timerdauer zwischen 1 Sekunde und 24 Stunden einstellen." }
        val millis = sekunden * 1000
        setzeLaufend(KochTimerStand(UUID.randomUUID().toString(), rezeptName, millis, jetzt() + millis, rezeptId, schrittIndex))
    }

    @Synchronized
    fun pausieren() {
        val aktuell = zustand.value ?: return
        if (!aktuell.aktiv) return
        val rest = aktuell.verbleibend(jetzt())
        // Ein bereits fälliger Alarm darf durch einen späten Tastendruck nicht verloren gehen.
        if (rest == 0L) return
        speichere(aktuell.copy(restMillis = rest, ablaufMillis = null))
        alarm.abbrechen()
    }

    @Synchronized
    fun fortsetzen() {
        val aktuell = zustand.value ?: return
        if (aktuell.aktiv || aktuell.restMillis <= 0) return
        setzeLaufend(aktuell.copy(kennung = UUID.randomUUID().toString(), ablaufMillis = jetzt() + aktuell.restMillis))
    }

    @Synchronized
    fun stoppen(kennung: String? = null) {
        val aktuell = zustand.value ?: return
        if (kennung != null && kennung != aktuell.kennung) return
        speichere(aktuell.copy(restMillis = 0, ablaufMillis = null))
        alarm.abbrechen()
    }

    /** Veraltete oder doppelt zugestellte Broadcasts dürfen keinen zweiten Alarm auslösen. */
    @Synchronized
    fun abgelaufen(kennung: String) {
        val aktuell = zustand.value ?: return
        if (aktuell.kennung != kennung || !aktuell.aktiv) return
        if (aktuell.verbleibend(jetzt()) > 0) {
            alarm.planen(aktuell)
            return
        }
        alarm.melden(aktuell.rezeptName)
        speichere(aktuell.copy(restMillis = 0, ablaufMillis = null))
    }

    /** Nach einer Änderung der Wanduhr wird der Systemalarm aus derselben Restzeit neu geplant. */
    @Synchronized
    fun neuPlanen() {
        zustand.value?.takeIf { it.aktiv }?.let { alarm.planen(it) }
    }

    private fun setzeLaufend(neu: KochTimerStand) {
        // Erst dauerhaft sichern, dann planen. Bei verweigerter Berechtigung bleibt der alte Stand.
        val vorher = zustand.value
        speicher.speichern(neu)
        try {
            alarm.planen(neu)
        } catch (fehler: Exception) {
            if (vorher != null) speicher.speichern(vorher)
            else speicher.speichern(neu.copy(restMillis = 0, ablaufMillis = null))
            throw fehler
        }
        zustand.value = neu
    }

    private fun speichere(neu: KochTimerStand) {
        speicher.speichern(neu)
        zustand.value = neu
    }

    companion object {
        const val MAX_SEKUNDEN = 24 * 60 * 60L
    }
}
