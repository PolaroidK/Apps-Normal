package de.solvex.bellacucina.ui.navigation

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import de.solvex.bellacucina.data.KorbiUebergabe

/** Android-Transport für den Vertrag in project/bella-cucina/docs/KORBI-UEBERGABE.md. Keine Cloud-Zugriffe. */
class KorbiImportContract : ActivityResultContract<KorbiUebergabe, KorbiImportContract.Ergebnis>() {
    data class Ergebnis(val bestaetigt: Boolean, val requestId: String?, val abgebrochen: Boolean)

    override fun createIntent(context: Context, input: KorbiUebergabe): Intent =
        Intent(ACTION).setPackage(PACKAGE_NAME).setType(MIME_TYPE).putExtra(EXTRA_PAYLOAD, input.json)

    override fun parseResult(resultCode: Int, intent: Intent?): Ergebnis = Ergebnis(
        bestaetigt = resultCode == Activity.RESULT_OK && intent?.getStringExtra(EXTRA_STATUS) == "imported",
        requestId = intent?.getStringExtra(EXTRA_REQUEST_ID),
        abgebrochen = resultCode == Activity.RESULT_CANCELED
    )

    companion object {
        const val PACKAGE_NAME = "com.yvesproductivity.korbi"
        const val ACTION = "com.yvesproductivity.korbi.action.IMPORT_INGREDIENTS"
        const val MIME_TYPE = "application/vnd.com.yvesproductivity.korbi.ingredients+json"
        const val EXTRA_PAYLOAD = "com.yvesproductivity.korbi.extra.PAYLOAD"
        const val EXTRA_REQUEST_ID = "com.yvesproductivity.korbi.extra.REQUEST_ID"
        const val EXTRA_STATUS = "com.yvesproductivity.korbi.extra.STATUS"
    }
}
