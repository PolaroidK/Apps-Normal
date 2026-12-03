package de.solvex.plansync

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.widget.TextView
import de.solvex.androidtest.Kernaktion
import de.solvex.plansync.data.Shift
import de.solvex.plansync.data.ShiftType
import de.solvex.plansync.util.PlanSyncTime
import de.solvex.plansync.widget.PlanSyncWidgetBridge
import de.solvex.plansync.widget.PlanSyncWidgetProvider
import org.junit.Assert.assertEquals
import org.robolectric.Shadows
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Kernaktion der Handy-App für den Grundtest: Eine Schicht des Dienstplans
 * landet im lokalen Schnappschuss und erscheint im Startbildschirm-Widget.
 *
 * Das Speichern in Firestore braucht Anmeldung und Gegenstelle. Offline bleibt
 * der Weg, den MainScreen mit jeder Dienstplanänderung geht: die Schichtliste
 * an PlanSyncWidgetBridge übergeben. Geprüft wird über ein frisch platziertes
 * Widget, das allein aus dem gespeicherten Stand zeichnet.
 */
class SchichtKernaktion : Kernaktion {
    private val tag = LocalDate.now().plusDays(1)
    private val schicht = Shift(
        id = "grundtest-schicht",
        userId = KENNUNG,
        userName = "Grundtest",
        syncGroupId = KENNUNG,
        type = ShiftType.MORNING,
        startTimeEpoch = PlanSyncTime.toEpochSeconds(tag.atTime(6, 0)),
        endTimeEpoch = PlanSyncTime.toEpochSeconds(tag.atTime(14, 0)),
    )

    override fun ausfuehren(app: Activity) {
        PlanSyncWidgetBridge.publishSnapshot(app, KENNUNG, "Grundtest", "DB Sicherheit", listOf(schicht))
    }

    override fun pruefen(app: Activity) {
        val widgets = Shadows.shadowOf(AppWidgetManager.getInstance(app))
        val widget = widgets.getViewFor(widgets.createWidget(PlanSyncWidgetProvider::class.java, R.layout.widget_plansync))
        assertEquals("Das Widget zeigt die gespeicherte Schicht nicht.", "Früh",
            widget.findViewById<TextView>(R.id.widget_shift_type).text.toString())
        assertEquals("Datum und Zeit der Schicht fehlen im Widget.", "${tag.format(DateTimeFormatter.ofPattern("dd.MM."))} · 06:00 - 14:00",
            widget.findViewById<TextView>(R.id.widget_time).text.toString())
    }

    private companion object {
        const val KENNUNG = "grundtest-nutzer"
    }
}
