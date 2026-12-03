package de.solvex.store

import android.app.Activity
import de.solvex.androidtest.Kernaktion
import de.solvex.store.data.AndroidDownloadRepository
import de.solvex.store.domain.model.AppModel
import de.solvex.store.domain.repository.DownloadStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/**
 * Kernaktion der Handy-App für den Grundtest: Eine verfügbare Aktualisierung
 * wird über die echte Aktualisierungswarteschlange der gestarteten App
 * vorgemerkt. Den Download nimmt der DownloadManager von Robolectric entgegen,
 * ohne das Netz zu erreichen; installiert wird nichts.
 */
class GrundtestKernaktion : Kernaktion {
    override fun ausfuehren(app: Activity) {
        val downloads = warteschlange(app)
        assertEquals("Vor der Aktion darf keine Aktualisierung vorgemerkt sein.",
            DownloadStatus.Idle, status(downloads))
        runBlocking { downloads.downloadApk(AKTUALISIERUNG) }
    }

    override fun pruefen(app: Activity) {
        val status = status(warteschlange(app))
        assertTrue("Die vorgemerkte Aktualisierung muss als laufender Download erhalten bleiben, war aber $status.",
            status is DownloadStatus.Downloading)
    }

    private fun warteschlange(app: Activity): AndroidDownloadRepository = (app as MainActivity).downloads

    private fun status(downloads: AndroidDownloadRepository): DownloadStatus =
        runBlocking { downloads.getDownloadStatus(AKTUALISIERUNG.packageName).first() }

    private companion object {
        val AKTUALISIERUNG = AppModel(
            appName = "Grundtest-App",
            packageName = "de.solvex.grundtest.beispiel",
            apkUrl = "https://example.invalid/grundtest.apk",
            versionCode = 2,
        )
    }
}
