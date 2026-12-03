package de.solvex.bellacucina.funktionen.kochtimer

import de.solvex.bellacucina.data.*
import org.junit.Assert.*
import org.junit.Test

class KochTimerRepositoryTest {
    private var zeit = 1_000L
    private val speicher = object : TimerSpeicher {
        var wert: KochTimerStand? = null
        override fun laden() = wert
        override fun speichern(stand: KochTimerStand) { wert = stand }
    }
    private val alarm = object : TimerAlarm {
        var geplant: KochTimerStand? = null
        var meldungen = 0
        var verweigert = false
        override fun planen(stand: KochTimerStand) {
            check(!verweigert) { "Freigabe fehlt" }
            geplant = stand
        }
        override fun abbrechen() { geplant = null }
        override fun melden(rezeptName: String) { meldungen++ }
    }
    private fun repository() = KochTimerRepository(speicher, alarm) { zeit }

    @Test fun geraeteschlafWirdOhneEinzigenTickMitgezaehlt() {
        val timer = repository()
        timer.starten(3600, "Kuchen")
        zeit += 2_700_001
        assertEquals(900L, timer.sekunden())
        zeit += 899_999
        timer.abgelaufen(alarm.geplant!!.kennung)
        assertEquals(0L, timer.sekunden())
        assertEquals(1, alarm.meldungen)
        assertFalse(timer.stand.value!!.aktiv)
    }

    @Test fun pauseUndFortsetzenErhaltenAuchAngebrocheneSekunden() {
        val timer = repository()
        timer.starten(60, "Kuchen")
        zeit += 10_250
        val alteKennung = timer.stand.value!!.kennung
        timer.pausieren()
        assertNull(alarm.geplant)
        zeit += 120_000
        assertEquals(50L, timer.sekunden())
        timer.fortsetzen()
        assertEquals(zeit + 49_750, alarm.geplant!!.ablaufMillis)
        timer.abgelaufen(alteKennung)
        assertEquals(0, alarm.meldungen)
    }

    @Test fun neuerProzessLaedtDieselbeAblaufzeit() {
        repository().starten(60, "Kuchen")
        zeit += 45_000
        val neu = repository()
        assertEquals(15L, neu.sekunden())
        zeit += 15_000
        neu.abgelaufen(neu.stand.value!!.kennung)
        assertEquals(1, alarm.meldungen)
    }

    @Test fun ersetzterUndDoppelterAlarmBleibenStumm() {
        val timer = repository()
        timer.starten(10, "Kuchen")
        val alt = timer.stand.value!!.kennung
        timer.starten(20, "Brot")
        val neu = timer.stand.value!!.kennung
        zeit += 20_000
        timer.abgelaufen(alt)
        assertEquals(0, alarm.meldungen)
        timer.abgelaufen(neu)
        timer.abgelaufen(neu)
        assertEquals(1, alarm.meldungen)
    }

    @Test fun fehlendeFreigabeErhaeltVorherigenTimer() {
        val timer = repository()
        timer.starten(60, "Kuchen")
        val vorher = timer.stand.value
        alarm.verweigert = true
        assertThrows(IllegalStateException::class.java) { timer.starten(120, "Brot") }
        assertEquals(vorher, timer.stand.value)
        assertEquals(vorher, speicher.wert)
        assertEquals(vorher, alarm.geplant)
    }

    @Test fun zuFrueherAlarmWirdNeuGeplantUndFaelligerNichtPausiert() {
        val timer = repository()
        timer.starten(60, "Kuchen")
        val kennung = timer.stand.value!!.kennung
        timer.abgelaufen(kennung)
        assertEquals(0, alarm.meldungen)
        zeit += 60_000
        timer.pausieren()
        assertTrue(timer.stand.value!!.aktiv)
        timer.abgelaufen(kennung)
        assertEquals(1, alarm.meldungen)
    }

    @Test fun nullUndUeberlaufWerdenAbgewiesen() {
        val timer = repository()
        assertThrows(IllegalArgumentException::class.java) { timer.starten(0, "Kuchen") }
        assertThrows(IllegalArgumentException::class.java) { timer.starten(Long.MAX_VALUE, "Kuchen") }
        assertNull(alarm.geplant)
    }

    @Test fun stoppenLoeschtAlarmUndVeralteteStopAktionKannNachfolgerNichtStoppen() {
        val timer = repository()
        timer.starten(10, "Kuchen")
        val alt = timer.stand.value!!.kennung
        timer.starten(20, "Brot")
        val neu = timer.stand.value!!.kennung
        timer.stoppen(alt)
        assertTrue(timer.stand.value!!.aktiv)
        timer.stoppen(neu)
        assertNull(alarm.geplant)
        assertFalse(timer.stand.value!!.aktiv)
        zeit += 20_000
        timer.abgelaufen(neu)
        assertEquals(0, alarm.meldungen)
    }
}
