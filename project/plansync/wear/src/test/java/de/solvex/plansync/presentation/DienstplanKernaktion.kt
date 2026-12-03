package de.solvex.plansync.presentation

import android.app.Activity
import com.google.android.gms.wearable.DataMap
import de.solvex.androidtest.Kernaktion
import de.solvex.plansync.data.STATUS_PHONE
import de.solvex.plansync.data.WearPlanRepository
import de.solvex.plansync.data.ShiftType
import de.solvex.plansync.util.PlanSyncTime
import de.solvex.plansync.widget.WearSnapshotStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import java.time.LocalDate

/**
 * Kernaktion der Uhr für den Grundtest: Der Dienstplan vom Handy kommt an,
 * wird gespeichert und steht danach für Kachel und App bereit.
 *
 * Ohne Kopplung und Netz ist das der Weg, auf dem die Uhr ihren Plan erhält.
 * Die Nachricht hat den Aufbau, den WearSyncBridge auf dem Handy sendet, und
 * geht durch denselben Empfang wie im WearDataService.
 */
class DienstplanKernaktion : Kernaktion {
    private val tag = LocalDate.now().plusDays(1)

    override fun ausfuehren(app: Activity) {
        val nachricht = DataMap().apply {
            putString("uid", KENNUNG)
            putString("userName", "Grundtest")
            putString("company", "DB Sicherheit")
            putInt("shiftCount", 1)
            putString("shift0Id", "grundtest-schicht")
            putString("shift0UserId", KENNUNG)
            putString("shift0Type", ShiftType.MORNING.name)
            putLong("shift0StartTimeEpoch", PlanSyncTime.toEpochSeconds(tag.atTime(6, 0)))
            putLong("shift0EndTimeEpoch", PlanSyncTime.toEpochSeconds(tag.atTime(14, 0)))
        }
        assertNotNull("Die Uhr hat den Dienstplan vom Handy abgewiesen.", WearSnapshotStore.applyPhoneSnapshot(app, nachricht))
    }

    override fun pruefen(app: Activity) {
        val kachel = WearSnapshotStore.currentOrNextShift(app)
        assertEquals("Die Kachel zeigt die gespeicherte Schicht nicht.", "Früh", kachel?.type)

        val plan = WearPlanRepository(app.applicationContext)
        try {
            val stand = plan.state.value
            assertEquals("Die App stellt den Plan vom Handy nicht wieder her.", "grundtest-schicht", stand.myNext?.id ?: stand.myToday?.id)
            assertEquals("Ohne Anmeldung muss der Stand als vom Handy gekennzeichnet sein.", STATUS_PHONE, stand.status)
        } finally {
            plan.close()
        }
    }

    private companion object {
        const val KENNUNG = "grundtest-nutzer"
    }
}
