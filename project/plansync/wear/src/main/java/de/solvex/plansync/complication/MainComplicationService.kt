package de.solvex.plansync.complication

import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import de.solvex.plansync.widget.WearSnapshotStore

class MainComplicationService : SuspendingComplicationDataSourceService() {

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        if (type != ComplicationType.SHORT_TEXT) {
            return null
        }
        return createComplicationData("Spät", "PlanSync Schicht")
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData {
        val shift = WearSnapshotStore.currentOrNextShift(this)
        val text = shift?.type ?: "Plan"
        val description = shift?.let {
            listOf("PlanSync", it.type, it.timeText, if (it.homeOffice) "Homeoffice" else "")
                .filter { part -> part.isNotBlank() }
                .joinToString(", ")
        } ?: "PlanSync öffnen"
        return createComplicationData(text.take(7), description)
    }

    private fun createComplicationData(text: String, contentDescription: String) =
        ShortTextComplicationData.Builder(
            text = PlainComplicationText.Builder(text).build(),
            contentDescription = PlainComplicationText.Builder(contentDescription).build()
        ).build()
}
