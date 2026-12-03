package de.solvex.bellacucina.data

import kotlinx.coroutines.flow.Flow

/** Öffentliche Datenzugriffe des Importablaufs; für Tests vollständig ersetzbar. */
interface ImportRepository {
    data class Konto(val uid: String, val istImporteur: Boolean)
    val konto: Flow<Konto?>
    suspend fun kategorien(): List<String>
    suspend fun vorschlaege(istImporteur: Boolean): List<RezeptImportDaten.Vorschlag>
    suspend fun erkennen(quelle: RezeptImportDaten.Quelle, kategorien: List<String>): RezeptImportDaten.Ergebnis
    suspend fun speichern(rezept: RezeptImportDaten.ErkanntesRezept, bild: ByteArray?): Int
    suspend fun vorschlagen(name: String, adresse: String, notiz: String)
    suspend fun vorschlagBearbeiten(id: String, aktion: VorschlagAktion)
    suspend fun kategorieSpeichern(name: String)

    enum class VorschlagAktion { ERLEDIGEN, ABLEHNEN, ZURUECKZIEHEN }
}
