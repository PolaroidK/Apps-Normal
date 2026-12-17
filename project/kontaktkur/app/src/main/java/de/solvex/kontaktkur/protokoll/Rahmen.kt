package de.solvex.kontaktkur.protokoll

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** Rahmen nach dem Vertrag: 4 Byte Länge (Big Endian, vorzeichenlos) und die Nachricht als UTF-8-JSON. */
object Rahmen {
    const val HOECHSTE_GROESSE = 16 * 1024 * 1024

    fun schreiben(ziel: OutputStream, nachricht: Nachricht) {
        val daten = ProtokollJson.schreiben(nachricht).toByteArray(Charsets.UTF_8)
        if (daten.size > HOECHSTE_GROESSE) throw IOException("Die Nachricht ist größer als 16 MiB.")
        val aus = DataOutputStream(ziel)
        aus.writeInt(daten.size)
        aus.write(daten)
        aus.flush()
    }

    /** Liest einen Rahmen; null am sauberen Ende des Datenstroms. */
    fun lesen(quelle: InputStream): Nachricht? {
        val ein = DataInputStream(quelle)
        val laenge = try {
            ein.readInt()
        } catch (_: EOFException) {
            return null
        }
        if (laenge < 0 || laenge > HOECHSTE_GROESSE) throw IOException("Rahmen mit unzulässiger Länge $laenge.")
        val daten = ByteArray(laenge)
        ein.readFully(daten)
        return ProtokollJson.lesen(String(daten, Charsets.UTF_8))
    }
}
