package de.solvex.bellacucina.data

import com.google.firebase.auth.FirebaseAuth
import de.solvex.bellacucina.data.cloud.RezeptImport
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Verbindet den Import mit Kontositzung, Erkennung und Persistenz. */
class FirebaseImportRepository(private val rezepte: RezeptRepository) : ImportRepository {
    override val konto = callbackFlow {
        val auth = FirebaseAuth.getInstance()
        val listener = FirebaseAuth.AuthStateListener { quelle ->
            trySend(quelle.currentUser?.let {
                ImportRepository.Konto(it.uid, it.uid == RezeptImport.IMPORTEUR_UID)
            })
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    override suspend fun kategorien() =
        (rezepte.alleKategorienamen() + StandardKategorien + RezeptImport.ladeEigeneKategorien())
            .distinctBy { it.lowercase() }.sortedBy { it.lowercase() }

    override suspend fun vorschlaege(istImporteur: Boolean) =
        if (istImporteur) RezeptImport.ladeOffeneVorschlaege() else RezeptImport.ladeEigeneVorschlaege()

    override suspend fun erkennen(quelle: RezeptImportDaten.Quelle, kategorien: List<String>) =
        RezeptImport.erkenne(quelle, kategorien)

    override suspend fun speichern(rezept: RezeptImportDaten.ErkanntesRezept, bild: ByteArray?) =
        RezeptImport.speichere(rezept, bild)

    override suspend fun vorschlagen(name: String, adresse: String, notiz: String) =
        RezeptImport.sendeVorschlag(name, adresse, notiz)

    override suspend fun vorschlagBearbeiten(id: String, aktion: ImportRepository.VorschlagAktion) {
        when (aktion) {
            ImportRepository.VorschlagAktion.ERLEDIGEN -> RezeptImport.erledigeVorschlag(id)
            ImportRepository.VorschlagAktion.ABLEHNEN -> RezeptImport.lehneVorschlagAb(id)
            ImportRepository.VorschlagAktion.ZURUECKZIEHEN -> RezeptImport.zieheVorschlagZurueck(id)
        }
    }

    override suspend fun kategorieSpeichern(name: String) {
        RezeptImport.speichereEigeneKategorie(name)
    }
}
