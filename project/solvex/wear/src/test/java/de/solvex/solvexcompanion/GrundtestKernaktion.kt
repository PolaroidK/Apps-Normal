package de.solvex.solvexcompanion

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import de.solvex.androidtest.Kernaktion
import de.solvex.solvexcompanion.service.WatchAppScanner
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.robolectric.Shadows.shadowOf

/**
 * Kernaktion der Uhr-App für den Grundtest: Die Uhr meldet dem Handy ihre
 * installierten Apps samt Version; daran erkennt das Handy fällige
 * Uhr-Aktualisierungen. Übertragung und Installation einer APK brauchen eine
 * echte Gegenstelle. Die Aktion stellt deshalb deren Ergebnis im
 * Paketverwalter von Robolectric her, eine empfangene und installierte App,
 * und prüft, dass die Meldung der Uhr sie mit ihrer Version enthält.
 */
class GrundtestKernaktion : Kernaktion {
    override fun ausfuehren(app: Activity) {
        assertNull("Vor der Aktion darf die Uhr die Beispiel-App nicht melden.", gemeldet(app, PAKET))
        val paketverwalter = shadowOf(app.packageManager)
        paketverwalter.installPackage(PackageInfo().apply {
            packageName = PAKET
            versionName = "1.7"
            longVersionCode = 7
            applicationInfo = ApplicationInfo().apply { packageName = PAKET }
        })
        val start = ComponentName(PAKET, "$PAKET.MainActivity")
        paketverwalter.addActivityIfNotPresent(start)
        paketverwalter.addIntentFilterForActivity(start, IntentFilter(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        })
    }

    override fun pruefen(app: Activity) {
        val beispiel = gemeldet(app, PAKET)
        assertNotNull("Die Uhr muss die installierte Beispiel-App melden.", beispiel)
        assertEquals("Die Uhr muss die Version der Beispiel-App melden.", 7L, beispiel!!.getLong("versionCode"))
        assertEquals("Die Uhr muss die Versionsbezeichnung der Beispiel-App melden.", "1.7", beispiel.getString("versionName"))
        val eigene = gemeldet(app, app.packageName)
        assertNotNull("Die Uhr muss auch Solvex selbst melden.", eigene)
        assertEquals("Die Uhr muss die installierte Solvex-Version melden.",
            app.packageManager.getPackageInfo(app.packageName, 0).longVersionCode, eigene!!.getLong("versionCode"))
    }

    private fun gemeldet(app: Activity, paket: String): JSONObject? {
        val meldung = JSONArray(WatchAppScanner.getInstalledAppsJson(app))
        return (0 until meldung.length()).map(meldung::getJSONObject).firstOrNull { it.getString("packageName") == paket }
    }

    private companion object {
        const val PAKET = "de.solvex.grundtest.uhrapp"
    }
}
