package de.solvex.bellacucina.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/** Liefert kompakte Bilddaten für SQLite. Keine Bilddateien im Dateisystem. */
fun interface BildDownload {
    suspend fun laden(url: String): ByteArray
}

class HttpBildDownload : BildDownload {
    override suspend fun laden(url: String): ByteArray = withContext(Dispatchers.IO) {
        val adresse = URL(url)
        require(adresse.protocol == "https") { "Rezeptbilder benötigen HTTPS." }
        val verbindung = adresse.openConnection() as HttpURLConnection
        verbindung.connectTimeout = 10_000
        verbindung.readTimeout = 15_000
        try {
            check(verbindung.responseCode in 200..299) { "Rezeptbild konnte nicht geladen werden." }
            val roh = verbindung.inputStream.use { quelle ->
                val ausgabe = ByteArrayOutputStream()
                val puffer = ByteArray(8192)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val anzahl = quelle.read(puffer)
                    if (anzahl < 0) break
                    check(ausgabe.size() + anzahl <= 12 * 1024 * 1024) { "Rezeptbild ist zu groß." }
                    ausgabe.write(puffer, 0, anzahl)
                }
                ausgabe.toByteArray()
            }
            val grenzen = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(roh, 0, roh.size, grenzen)
            check(grenzen.outWidth > 0 && grenzen.outHeight > 0) { "Ungültiges Rezeptbild." }
            var schritt = 1
            while (maxOf(grenzen.outWidth, grenzen.outHeight) / schritt > 1600) schritt *= 2
            val bitmap = checkNotNull(BitmapFactory.decodeByteArray(roh, 0, roh.size,
                BitmapFactory.Options().apply { inSampleSize = schritt }))
            try {
                val faktor = minOf(1f, 1200f / maxOf(bitmap.width, bitmap.height))
                val klein = bitmap.scale(
                    (bitmap.width * faktor).toInt().coerceAtLeast(1),
                    (bitmap.height * faktor).toInt().coerceAtLeast(1), true)
                try {
                    var qualitaet = 85
                    var daten: ByteArray
                    do {
                        val ausgabe = ByteArrayOutputStream()
                        check(klein.compress(Bitmap.CompressFormat.JPEG, qualitaet, ausgabe))
                        daten = ausgabe.toByteArray()
                        qualitaet -= 15
                    } while (daten.size > MAX_BILD_BYTES && qualitaet >= 25)
                    check(daten.size <= MAX_BILD_BYTES) { "Rezeptbild bleibt zu groß für den lokalen Speicher." }
                    daten
                } finally { if (klein !== bitmap) klein.recycle() }
            } finally { bitmap.recycle() }
        } finally { verbindung.disconnect() }
    }

    companion object { const val MAX_BILD_BYTES = 512 * 1024 }
}
