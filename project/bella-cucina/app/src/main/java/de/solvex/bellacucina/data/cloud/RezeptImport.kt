package de.solvex.bellacucina.data.cloud

import android.util.Base64
import de.solvex.bellacucina.data.RezeptImportDaten.Vorschlag
import de.solvex.bellacucina.data.RezeptImportDaten.Quelle
import de.solvex.bellacucina.data.RezeptImportDaten.Zutatengruppe
import de.solvex.bellacucina.data.RezeptImportDaten.ErkanntesRezept
import de.solvex.bellacucina.data.RezeptImportDaten.Ergebnis
import kotlinx.coroutines.CancellationException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import de.solvex.bellacucina.data.EigeneKategorienService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Rezeptimport aus einem Foto oder von einer Webseite.
 *
 * Die Erkennung läuft nicht in der App, sondern im Cloudflare-Worker
 * (`web/worker`). Der Grund ist der API-Schlüssel: er liegt dort als Secret und
 * darf nicht in eine App, die sich auseinandernehmen lässt. Die App schickt die
 * Quelle mit ihrem Firebase-Anmeldetoken hin und bekommt ein geprüftes Rezept
 * zurück.
 *
 * **Geschrieben wird hier**, nicht im Worker – erst nachdem ein Mensch das
 * Ergebnis im Formular geprüft hat. Der Worker erkennt nur.
 *
 * Jeder Aufruf kostet Geld (etwa 5 Cent). Deshalb gilt agent-rules.json, Web-Regeln: keine
 * Schleifen, keine Stapelläufe, keine Hintergrundaufgaben – ein Aufruf je
 * bewusster Handlung.
 */
object RezeptImport {

    private const val ENDPUNKT =
        "https://bella-cucina-import.benjamin-alexander-klewer.workers.dev/import"

    /** Zeitgrenzen: die Erkennung eines langen Rezepts dauert gut eine halbe Minute. */
    private const val VERBINDUNG_ZEITGRENZE = 15_000
    private const val ANTWORT_ZEITGRENZE = 120_000

    /** Die uid des Kontos mit Schreibrechten auf zentrale Bestandsdaten. */
    const val IMPORTEUR_UID = "OHKvBQmTHxaUBImcnjbOZCUbL172"

    /** Sendet einen neuen Rezeptvorschlag ab. */
    suspend fun sendeVorschlag(name: String, adresse: String, notiz: String) = withContext(Dispatchers.IO) {
        val nutzer = FirebaseAuth.getInstance().currentUser ?: return@withContext
        val daten = hashMapOf(
            "name" to name.trim(),
            "adresse" to adresse.trim(),
            "notiz" to notiz.trim(),
            "vorgeschlagenVon" to nutzer.uid,
            "vorgeschlagenVonName" to (nutzer.email?.split("@")?.firstOrNull() ?: "Unbekannt"),
            "status" to "offen",
            "erstelltAm" to FieldValue.serverTimestamp()
        )
        FirebaseFirestore.getInstance().collection("vorschlaege").add(daten).await()
    }

    /** Lädt die eigenen Vorschläge des angemeldeten Kontos. */
    suspend fun ladeEigeneVorschlaege(): List<Vorschlag> = withContext(Dispatchers.IO) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return@withContext emptyList()
        try {
            val schnappschuss = FirebaseFirestore.getInstance().collection("vorschlaege")
                .whereEqualTo("vorgeschlagenVon", uid)
                .orderBy("erstelltAm", Query.Direction.DESCENDING)
                .get().await()
            schnappschuss.documents.map { d ->
                Vorschlag(
                    id = d.id,
                    name = d.getString("name") ?: "",
                    adresse = d.getString("adresse") ?: "",
                    notiz = d.getString("notiz") ?: "",
                    vorgeschlagenVon = d.getString("vorgeschlagenVon") ?: "",
                    vorgeschlagenVonName = d.getString("vorgeschlagenVonName") ?: "",
                    status = d.getString("status") ?: "offen"
                )
            }
        } catch (abbruch: CancellationException) {
            throw abbruch
        } catch (fehler: Exception) {
            throw ImportFehler("Deine Vorschläge konnten nicht geladen werden. Bitte später erneut versuchen.")
        }
    }

    /** Lädt alle noch nicht bearbeiteten Vorschläge (nur für den Importeur). */
    suspend fun ladeOffeneVorschlaege(): List<Vorschlag> = withContext(Dispatchers.IO) {
        if (FirebaseAuth.getInstance().currentUser?.uid != IMPORTEUR_UID) return@withContext emptyList()
        try {
            val schnappschuss = FirebaseFirestore.getInstance().collection("vorschlaege")
                .whereEqualTo("status", "offen")
                .orderBy("erstelltAm", Query.Direction.ASCENDING)
                .get().await()
            schnappschuss.documents.map { d ->
                Vorschlag(
                    id = d.id,
                    name = d.getString("name") ?: "",
                    adresse = d.getString("adresse") ?: "",
                    notiz = d.getString("notiz") ?: "",
                    vorgeschlagenVon = d.getString("vorgeschlagenVon") ?: "",
                    vorgeschlagenVonName = d.getString("vorgeschlagenVonName") ?: "",
                    status = d.getString("status") ?: "offen"
                )
            }
        } catch (abbruch: CancellationException) {
            throw abbruch
        } catch (fehler: Exception) {
            throw ImportFehler("Offene Vorschläge konnten nicht geladen werden. Bitte später erneut versuchen.")
        }
    }

    /** Markiert einen Vorschlag als übernommen. */
    suspend fun erledigeVorschlag(id: String) = withContext(Dispatchers.IO) {
        if (FirebaseAuth.getInstance().currentUser?.uid != IMPORTEUR_UID) return@withContext
        FirebaseFirestore.getInstance().collection("vorschlaege").document(id)
            .update("status", "erledigt").await()
    }

    /** Markiert einen Vorschlag als abgelehnt. */
    suspend fun lehneVorschlagAb(id: String) = withContext(Dispatchers.IO) {
        if (FirebaseAuth.getInstance().currentUser?.uid != IMPORTEUR_UID) return@withContext
        FirebaseFirestore.getInstance().collection("vorschlaege").document(id)
            .update("status", "abgelehnt").await()
    }

    /** Löscht einen eigenen, noch offenen Vorschlag. */
    suspend fun zieheVorschlagZurueck(id: String) = withContext(Dispatchers.IO) {
        FirebaseFirestore.getInstance().collection("vorschlaege").document(id).delete().await()
    }

    /**
     * Liest die vom Nutzer angelegten Kategorien.
     *
     * Der Importeur liest sie aus Firestore (für alle sichtbar), andere Konten
     * nutzen nur den lokalen Speicher dieses Geräts. Beides wird zusammengeführt.
     */
    suspend fun ladeEigeneKategorien(): List<String> = withContext(Dispatchers.IO) {
        val eigene = mutableSetOf<String>()
        eigene.addAll(EigeneKategorienService.kategorien())

        try {
            val dok = FirebaseFirestore.getInstance()
                .collection("kategorien").document("eigene")
                .get().await()
            val namen = dok.get("namen") as? List<*>
            namen?.filterIsInstance<String>()?.let { eigene.addAll(it) }
        } catch (abbruch: CancellationException) {
            throw abbruch
        } catch (fehler: Exception) {
            // Ohne Leserecht oder bei Offline-Betrieb bleibt es bei den lokalen.
        }

        eigene.toList()
    }

    /**
     * Speichert eine neue Kategorie dauerhaft oder lokal.
     */
    suspend fun speichereEigeneKategorie(name: String) = withContext(Dispatchers.IO) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == IMPORTEUR_UID) {
            try {
                FirebaseFirestore.getInstance()
                    .collection("kategorien").document("eigene")
                    .set(
                        mapOf("namen" to FieldValue.arrayUnion(name)),
                        SetOptions.merge()
                    ).await()
            } catch (abbruch: CancellationException) {
            throw abbruch
        } catch (fehler: Exception) {
                // Bei Fehler auf lokale Ablage ausweichen
                EigeneKategorienService.hinzufuegen(name)
            }
        } else {
            EigeneKategorienService.hinzufuegen(name)
        }
    }

    /** Fehler mit einer Meldung, die der Bildschirm unverändert anzeigen kann. */
    class ImportFehler(meldung: String) : Exception(meldung)

    /**
     * Schickt eine Quelle an die Erkennung.
     *
     * `bekannteKategorien` sind die im Bestand vorhandenen Kategorien in ihrer
     * echten Schreibweise. Ohne sie würde die Erkennung eine feste Liste nutzen und
     * womöglich eine Langform schreiben, die in der Kategorieübersicht als zweiter
     * Eintrag erscheint – siehe project/bella-cucina/docs/DATENFORMAT.md.
     */
    suspend fun erkenne(quelle: Quelle, bekannteKategorien: List<String>): Ergebnis =
        withContext(Dispatchers.IO) {
            val nutzer = FirebaseAuth.getInstance().currentUser
                ?: throw ImportFehler("Zum Importieren muss ein Konto angemeldet sein.")
            val token = try {
                nutzer.getIdToken(false).await().token
            } catch (abbruch: CancellationException) {
            throw abbruch
        } catch (fehler: Exception) {
                throw ImportFehler("Das Anmeldetoken konnte nicht gelesen werden: ${fehler.message}")
            } ?: throw ImportFehler("Das Anmeldetoken fehlt. Bitte neu anmelden.")

            val koerper = JSONObject().apply {
                when (quelle) {
                    is Quelle.Adresse -> {
                        put("typ", "url")
                        put("inhalt", quelle.url)
                    }
                    is Quelle.Bild -> {
                        put("typ", "bild")
                        put("inhalt", Base64.encodeToString(quelle.daten, Base64.NO_WRAP))
                        put("medientyp", quelle.medientyp)
                    }
                }
                put("bekannteKategorien", JSONArray(bekannteKategorien))
            }

            val verbindung = (URL(ENDPUNKT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = VERBINDUNG_ZEITGRENZE
                readTimeout = ANTWORT_ZEITGRENZE
                doOutput = true
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }

            try {
                verbindung.outputStream.use { it.write(koerper.toString().toByteArray()) }

                val status = verbindung.responseCode
                // Bei einem Fehlerstatus liegt der Text im errorStream; inputStream
                // würde dort eine IOException werfen.
                val text = (if (status in 200..299) verbindung.inputStream else verbindung.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()

                if (status !in 200..299) {
                    val meldung = runCatching { JSONObject(text).optString("fehler") }.getOrNull()
                    throw ImportFehler(
                        meldung?.takeIf { it.isNotBlank() }
                            ?: "Die Erkennung antwortete mit $status."
                    )
                }
                leseErgebnis(JSONObject(text))
            } catch (fehler: ImportFehler) {
                throw fehler
            } catch (abbruch: CancellationException) {
            throw abbruch
        } catch (fehler: Exception) {
                throw ImportFehler("Die Erkennung ist nicht erreichbar: ${fehler.message}")
            } finally {
                verbindung.disconnect()
            }
        }

    private fun leseErgebnis(antwort: JSONObject): Ergebnis {
        val rohRezept = antwort.getJSONObject("rezept")
        val pruefung = antwort.optJSONObject("pruefung")
        val verbrauch = antwort.optJSONObject("verbrauch")
        val bild = antwort.optJSONObject("bildvorschlag")

        return Ergebnis(
            rezept = ErkanntesRezept(
                name = rohRezept.optString("name"),
                kategorien = rohRezept.optJSONArray("kategorien").alsTexte(),
                portionen = rohRezept.optInt("portionen", 1),
                zeit = rohRezept.optString("zeit"),
                schwierigkeit = rohRezept.optString("schwierigkeit"),
                zutatenGruppiert = rohRezept.optJSONArray("zutatenGruppiert").alsObjekte().map {
                    Zutatengruppe(
                        gruppe = it.optString("gruppe"),
                        zutaten = it.optJSONArray("zutaten").alsTexte()
                    )
                },
                zubereitung = rohRezept.optJSONArray("zubereitung").alsTexte(),
                zubereitungZutaten = rohRezept.optJSONArray("zubereitungZutaten").alsObjekte()
                    .map { it.optJSONArray("zutaten").alsTexte() },
                tipps = rohRezept.optString("tipps")
            ),
            fehler = pruefung?.optJSONArray("fehler").alsTexte(),
            warnungen = pruefung?.optJSONArray("warnungen").alsTexte(),
            eingabeTokens = verbrauch?.optInt("eingabeTokens") ?: 0,
            ausgabeTokens = verbrauch?.optInt("ausgabeTokens") ?: 0,
            bildvorschlag = bild?.optString("daten")?.takeIf { it.isNotBlank() }?.let {
                runCatching { Base64.decode(it, Base64.DEFAULT) }.getOrNull()
            },
            bildvorschlagTyp = bild?.optString("medientyp")?.takeIf { it.isNotBlank() },
            quellenhinweis = antwort.optString("quellenhinweis").takeIf { it.isNotBlank() }
        )
    }

    private fun JSONArray?.alsTexte(): List<String> =
        (0 until (this?.length() ?: 0)).mapNotNull { this?.optString(it)?.takeIf { t -> t.isNotBlank() } }

    private fun JSONArray?.alsObjekte(): List<JSONObject> =
        (0 until (this?.length() ?: 0)).mapNotNull { this?.optJSONObject(it) }

    /**
     * Speichert ein geprüftes Rezept und gibt die vergebene Nummer zurück.
     *
     * Die Nummer entsteht als höchste vorhandene + 1 in einer Transaktion. Sie kommt
     * bewusst nicht von der Erkennung: zwei gleichzeitige Importe würden sonst
     * dieselbe Nummer vergeben und einander überschreiben.
     *
     * Das Bild wird nach dem Rezept hochgeladen, weil der Dateiname die Nummer
     * enthält. Scheitert der Upload, bleibt das Rezept ohne Bild zurück – besser als
     * ein Bild ohne Rezept.
     */
    suspend fun speichere(
        rezept: ErkanntesRezept,
        bild: ByteArray? = null,
        addedBy: String? = null
    ): Int = withContext(Dispatchers.IO) {
        val db = FirebaseFirestore.getInstance()

        // Die höchste Nummer wird vor der Transaktion gelesen: Firestore erlaubt in
        // einer Transaktion keine Abfragen, nur den Zugriff auf Einzeldokumente.
        val bisher = db.collection("rezepte")
            .orderBy("id", Query.Direction.DESCENDING).limit(1).get().await()
        val hoechste = bisher.documents.firstOrNull()?.getLong("id")?.toInt() ?: 0

        val daten = hashMapOf<String, Any?>(
            "name" to rezept.name,
            "kategorien" to rezept.kategorien,
            "portionen" to rezept.portionen,
            "zeit" to rezept.zeit,
            "schwierigkeit" to rezept.schwierigkeit,
            "zutaten" to rezept.zutaten,
            "zutatenGruppiert" to rezept.zutatenGruppiert.map {
                mapOf("gruppe" to it.gruppe, "zutaten" to it.zutaten)
            },
            "zubereitung" to rezept.zubereitung,
            // Objektform wie im Bestand, nicht als verschachtelte Liste – Firestore
            // kann Arrays in Arrays nicht speichern.
            "zubereitungZutaten" to rezept.zubereitungZutaten.map { mapOf("zutaten" to it) },
            "tipps" to rezept.tipps,
            "addedBy" to addedBy
        )

        val id = db.runTransaction { transaktion ->
            for (kandidat in (hoechste + 1)..(hoechste + 20)) {
                val verweis = db.collection("rezepte").document(kandidat.toString())
                if (transaktion.get(verweis).exists()) continue
                transaktion.set(verweis, daten + ("id" to kandidat))
                return@runTransaction kandidat
            }
            throw IllegalStateException("Es konnte keine freie Rezeptnummer gefunden werden.")
        }.await()

        if (bild != null && bild.isNotEmpty()) {
            try {
                val ziel = FirebaseStorage.getInstance().reference
                    .child("rezept_bilder/rezept_${id}_${System.currentTimeMillis()}.jpg")
                ziel.putBytes(bild).await()
                val adresse = ziel.downloadUrl.await().toString()
                db.collection("rezepte").document(id.toString())
                    .update("imageUrl", adresse).await()
            } catch (abbruch: CancellationException) {
            throw abbruch
        } catch (fehler: Exception) {
                throw ImportFehler(
                    "Das Rezept ist als Nummer $id gespeichert, aber das Bild nicht: " +
                        "${fehler.message}. Es lässt sich in der WebApp nachtragen."
                )
            }
        }

        id
    }
}
