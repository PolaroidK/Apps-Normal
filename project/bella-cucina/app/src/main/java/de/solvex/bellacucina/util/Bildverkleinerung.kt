package de.solvex.bellacucina.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import androidx.core.graphics.scale
import android.net.Uri
import java.io.ByteArrayOutputStream

/**
 * Bringt ein Handyfoto auf eine Größe, die die Rezepterkennung annimmt.
 *
 * Nötig, weil ein Foto einer heutigen Handykamera 4 bis 12 MB hat. Base64 macht es
 * um ein Drittel größer, und der Import-Endpunkt nimmt höchstens 8 MB Base64 an –
 * ein unverkleinertes Foto scheitert also. Unabhängig davon bringt mehr als etwa
 * 1568 Pixel an der langen Kante der Erkennung keinen Gewinn, kostet aber Tokens
 * und damit Geld.
 *
 * Die Ausrichtung aus den EXIF-Daten wird angewandt: ein hochkant aufgenommenes
 * Foto liegt in der Datei oft quer, und eine gekippte Rezeptseite ist deutlich
 * schwerer zu lesen.
 */
object Bildverkleinerung {

    /** Empfehlung der Bilderkennung: darüber steigt nur der Tokenverbrauch. */
    private const val MAX_KANTE = 1568

    /** 85 % ist der übliche Kompromiss – Text bleibt scharf, die Datei klein. */
    private const val JPEG_GUETE = 85

    /**
     * Liest ein Bild aus einer Uri und gibt es als verkleinertes JPEG zurück.
     *
     * @return JPEG-Bytes oder null, wenn die Uri kein lesbares Bild enthält.
     */
    fun alsJpeg(context: Context, uri: Uri): ByteArray? {
        // Zweimal lesen: erst nur die Maße, um den Verkleinerungsfaktor zu
        // bestimmen, dann das Bild selbst. Das vermeidet, ein 12-Megapixel-Bild
        // vollständig in den Speicher zu laden.
        val masse = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, masse)
        } ?: return null
        if (masse.outWidth <= 0 || masse.outHeight <= 0) return null

        val optionen = BitmapFactory.Options().apply {
            inSampleSize = faktor(masse.outWidth, masse.outHeight)
        }
        val geladen = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, optionen)
        } ?: return null

        val gedreht = dreheNachExif(context, uri, geladen)
        val verkleinert = aufMaxKante(gedreht)

        return ByteArrayOutputStream().use { strom ->
            verkleinert.compress(Bitmap.CompressFormat.JPEG, JPEG_GUETE, strom)
            if (verkleinert !== gedreht) verkleinert.recycle()
            if (gedreht !== geladen) gedreht.recycle()
            geladen.recycle()
            strom.toByteArray()
        }
    }

    /**
     * Zweierpotenz, mit der beim Laden bereits ausgedünnt wird.
     *
     * BitmapFactory versteht nur Zweierpotenzen. Es wird bewusst eine Stufe zu
     * wenig ausgedünnt und danach genau skaliert – umgekehrt wäre das Ergebnis
     * unnötig weich.
     */
    private fun faktor(breite: Int, hoehe: Int): Int {
        var faktor = 1
        while (maxOf(breite, hoehe) / (faktor * 2) >= MAX_KANTE) faktor *= 2
        return faktor
    }

    private fun aufMaxKante(bild: Bitmap): Bitmap {
        val lang = maxOf(bild.width, bild.height)
        if (lang <= MAX_KANTE) return bild
        val verhaeltnis = MAX_KANTE.toFloat() / lang
        return bild.scale(
            (bild.width * verhaeltnis).toInt().coerceAtLeast(1),
            (bild.height * verhaeltnis).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun dreheNachExif(context: Context, uri: Uri, bild: Bitmap): Bitmap {
        val drehung = try {
            context.contentResolver.openInputStream(uri)?.use { strom ->
                when (ExifInterface(strom).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) {
            // Ohne EXIF-Daten bleibt das Bild, wie es ist – ein möglicherweise
            // gedrehtes Bild ist besser als gar keins.
            0f
        }

        if (drehung == 0f) return bild
        return Bitmap.createBitmap(
            bild, 0, 0, bild.width, bild.height,
            Matrix().apply { postRotate(drehung) },
            true
        )
    }
}
