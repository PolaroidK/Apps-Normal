package de.solvex.kontaktkur.protokoll

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Nachricht verletzt den Vertrag; die Gegenseite erhält dafür fehler ungueltigeNachricht. */
class UngueltigeNachrichtException(meldung: String) : Exception(meldung)

/** Abbildung der Nachrichten auf JSON nach contracts/protokoll.json. */
object ProtokollJson {
    /** Protokollversion dieser App (x-protokollversion des Vertrags). */
    const val VERSION = 2

    /** Älteste Protokollversion des Windows-Programms, die diese App versteht (x-aelteste-unterstuetzte-version). */
    const val AELTESTE_GEGENVERSION = 2

    const val HOECHSTE_PAKETGROESSE = 100
    const val HOECHSTES_PAKETGEWICHT = 250

    private val SPALTE = Regex("^data([1-9]|1[0-4])$")
    private const val HOECHSTE_WERTLAENGE = 65536

    fun schreiben(nachricht: Nachricht): String = when (nachricht) {
        is Hallo -> obj("hallo").put("protokoll", nachricht.protokoll)
            .put("aeltesteGegenversion", nachricht.aeltesteGegenversion).put("programm", nachricht.programm)
        is Koppeln -> obj("koppeln").put("code", nachricht.code).put("geraet", geraet(nachricht.geraet))
        is Gekoppelt -> obj("gekoppelt").put("geraeteId", nachricht.geraeteId).put("token", nachricht.token)
            .put("rechner", nachricht.rechner)
        is Anmelden -> obj("anmelden").put("geraeteId", nachricht.geraeteId).put("token", nachricht.token)
            .put("geraet", geraet(nachricht.geraet))
        is Angemeldet -> obj("angemeldet").put("rechner", nachricht.rechner)
        is KontakteLesen -> obj("kontakteLesen").put("id", nachricht.id)
        is KontakteAntwort -> obj("kontakte").put("id", nachricht.id)
            .put("konten", JSONArray(nachricht.konten.map(::konto)))
            .put("gruppen", JSONArray(nachricht.gruppen.map(::gruppe)))
            .put("rohkontakte", JSONArray(nachricht.rohkontakte.map(::rohkontakt)))
        is AenderungenAnwenden -> obj("aenderungenAnwenden").put("id", nachricht.id)
            .put("aenderungen", JSONArray(nachricht.aenderungen.map(::aenderung)))
        is Ergebnis -> obj("ergebnis").put("id", nachricht.id).put("status", nachricht.status.text).also { o ->
            nachricht.neueIds?.let { ids -> o.put("neueIds", JSONObject().also { n -> ids.forEach { (k, v) -> n.put(k, v) } }) }
            nachricht.konflikte?.let { o.put("konflikte", JSONArray(it)) }
            nachricht.gruppenKonflikte?.let { o.put("gruppenKonflikte", JSONArray(it)) }
        }
        is Ping -> obj("ping").put("id", nachricht.id)
        is Pong -> obj("pong").put("id", nachricht.id)
        is Fehler -> obj("fehler").put("code", nachricht.code.text).put("meldung", nachricht.meldung).also { o ->
            nachricht.id?.let { o.put("id", it) }
        }
    }.toString()

    fun lesen(text: String): Nachricht {
        try {
            val o = JSONObject(text)
            return when (val typ = o.text("typ")) {
                "hallo" -> Hallo(o.zahl("protokoll").toInt(), o.zahl("aeltesteGegenversion").toInt(), o.text("programm"))
                "koppeln" -> Koppeln(o.text("code"), geraetLesen(o.objekt("geraet")))
                "gekoppelt" -> Gekoppelt(o.text("geraeteId"), o.text("token"), o.text("rechner"))
                "anmelden" -> Anmelden(o.text("geraeteId"), o.text("token"), geraetLesen(o.objekt("geraet")))
                "angemeldet" -> Angemeldet(o.text("rechner"))
                "kontakteLesen" -> KontakteLesen(o.anfrageId())
                "kontakte" -> KontakteAntwort(
                    o.anfrageId(),
                    o.liste("konten").objekte().map(::kontoLesen),
                    o.liste("gruppen").objekte().map(::gruppeLesen),
                    o.liste("rohkontakte").objekte().map(::rohkontaktLesen),
                )
                "aenderungenAnwenden" -> {
                    val aenderungen = o.liste("aenderungen").objekte().map(::aenderungLesen)
                    if (aenderungen.isEmpty()) throw UngueltigeNachrichtException("Ein Paket braucht mindestens eine Änderung.")
                    AenderungenAnwenden(o.anfrageId(), aenderungen)
                }
                "ergebnis" -> Ergebnis(
                    o.anfrageId(),
                    ErgebnisStatus.entries.firstOrNull { it.text == o.text("status") }
                        ?: throw UngueltigeNachrichtException("Unbekannter Status."),
                    o.optJSONObject("neueIds")?.let { n -> n.keys().asSequence().associateWith { n.zahl(it) } },
                    o.optJSONArray("konflikte")?.let { a -> (0 until a.length()).map { a.zahlAn(it) } },
                    o.optJSONArray("gruppenKonflikte")?.let { a -> (0 until a.length()).map { a.zahlAn(it) } },
                )
                "ping" -> Ping(o.anfrageId())
                "pong" -> Pong(o.anfrageId())
                "fehler" -> Fehler(
                    FehlerCode.entries.firstOrNull { it.text == o.text("code") } ?: FehlerCode.INTERN,
                    o.text("meldung"),
                    if (o.has("id")) o.anfrageId() else null,
                )
                else -> throw UngueltigeNachrichtException("Unbekannter Nachrichtentyp „$typ“.")
            }
        } catch (fehler: JSONException) {
            throw UngueltigeNachrichtException("Die Nachricht ist kein gültiges JSON nach dem Vertrag: ${fehler.message}")
        }
    }

    private fun obj(typ: String) = JSONObject().put("typ", typ)

    private fun geraet(g: Geraet) = JSONObject().put("name", g.name).put("app", g.app).put("android", g.android)

    private fun geraetLesen(o: JSONObject) = Geraet(o.text("name"), o.text("app"), o.text("android"))

    private fun konto(k: Konto) = JSONObject().put("kontoTyp", k.kontoTyp).put("kontoName", k.kontoName)
        .put("anzeigename", k.anzeigename).put("beschreibbar", k.beschreibbar)

    private fun kontoLesen(o: JSONObject) =
        Konto(o.text("kontoTyp"), o.text("kontoName"), o.text("anzeigename"), o.wahr("beschreibbar"))

    private fun gruppe(g: Gruppe) = JSONObject().put("id", g.id).put("kontoTyp", g.kontoTyp).put("kontoName", g.kontoName)
        .put("titel", g.titel).put("systemId", g.systemId ?: JSONObject.NULL)

    private fun gruppeLesen(o: JSONObject) = Gruppe(
        o.zahl("id").also { if (it < 1) throw UngueltigeNachrichtException("Ungültige Gruppen-Id.") },
        o.text("kontoTyp"), o.text("kontoName"), o.text("titel"),
        if (o.isNull("systemId")) null else o.text("systemId"),
    )

    private fun werte(w: Map<String, String?>) = JSONObject().also { o ->
        w.forEach { (spalte, wert) -> o.put(spalte, wert ?: JSONObject.NULL) }
    }

    private fun werteLesen(o: JSONObject): Map<String, String?> = o.keys().asSequence().associateWith { spalte ->
        if (!SPALTE.matches(spalte)) throw UngueltigeNachrichtException("Unbekannte Spalte „$spalte“.")
        when (val wert = o.get(spalte)) {
            JSONObject.NULL -> null
            is String -> wert.also {
                if (it.length > HOECHSTE_WERTLAENGE) throw UngueltigeNachrichtException("Wert in $spalte ist zu lang.")
            }
            else -> throw UngueltigeNachrichtException("Wert in $spalte ist kein Text.")
        }
    }

    private fun rohkontakt(r: Rohkontakt) = JSONObject().put("id", r.id).put("kontaktId", r.kontaktId)
        .put("kontoTyp", r.kontoTyp).put("kontoName", r.kontoName).put("version", r.version)
        .put("favorit", r.favorit).put("fotoVorhanden", r.fotoVorhanden)
        .put("daten", JSONArray(r.daten.map { d ->
            JSONObject().put("id", d.id).put("mimetyp", d.mimetyp).put("werte", werte(d.werte)).put("primaer", d.primaer)
        }))

    private fun rohkontaktLesen(o: JSONObject) = Rohkontakt(
        o.zahl("id"), o.zahl("kontaktId"), o.text("kontoTyp"), o.text("kontoName"), o.zahl("version"),
        o.wahr("favorit"), o.wahr("fotoVorhanden"),
        o.liste("daten").objekte().map { d -> Datenzeile(d.zahl("id"), d.text("mimetyp"), werteLesen(d.objekt("werte")), d.wahr("primaer")) },
    )

    private fun neueZeile(z: NeueDatenzeile) =
        JSONObject().put("mimetyp", z.mimetyp).put("werte", werte(z.werte)).put("primaer", z.primaer)

    private fun neueZeileLesen(o: JSONObject) =
        NeueDatenzeile(o.text("mimetyp").also(::mimetypPruefen), werteLesen(o.objekt("werte")), o.optWahr("primaer") ?: false)

    private fun aenderung(a: Aenderung): JSONObject = when (a) {
        is RohkontaktAnlegen -> JSONObject().put("art", "rohkontaktAnlegen").put("ref", a.ref).put("kontoTyp", a.kontoTyp)
            .put("kontoName", a.kontoName).put("favorit", a.favorit).put("daten", JSONArray(a.daten.map(::neueZeile)))
            .also { o -> a.fotoVon?.let { o.put("fotoVon", it) } }
        is RohkontaktAendern -> JSONObject().put("art", "rohkontaktAendern").put("rohkontaktId", a.rohkontaktId)
            .put("erwarteteVersion", a.erwarteteVersion).also { o ->
                a.favorit?.let { o.put("favorit", it) }
                a.setzen?.let { s ->
                    o.put("setzen", JSONArray(s.map { z ->
                        JSONObject().put("datenId", z.datenId).put("werte", werte(z.werte)).also { j -> z.primaer?.let { j.put("primaer", it) } }
                    }))
                }
                a.hinzufuegen?.let { o.put("hinzufuegen", JSONArray(it.map(::neueZeile))) }
                a.entfernen?.let { o.put("entfernen", JSONArray(it)) }
                a.fotoVon?.let { o.put("fotoVon", it) }
            }
        is RohkontaktLoeschen -> JSONObject().put("art", "rohkontaktLoeschen").put("rohkontaktId", a.rohkontaktId)
            .put("erwarteteVersion", a.erwarteteVersion)
        is GruppeAnlegen -> JSONObject().put("art", "gruppeAnlegen").put("ref", a.ref).put("kontoTyp", a.kontoTyp)
            .put("kontoName", a.kontoName).put("titel", a.titel)
        is GruppeUmbenennen -> JSONObject().put("art", "gruppeUmbenennen").put("gruppeId", a.gruppeId).put("titel", a.titel)
        is GruppeLoeschen -> JSONObject().put("art", "gruppeLoeschen").put("gruppeId", a.gruppeId)
    }

    private fun aenderungLesen(o: JSONObject): Aenderung = when (val art = o.text("art")) {
        "rohkontaktAnlegen" -> RohkontaktAnlegen(
            o.text("ref").also(::refPruefen), o.text("kontoTyp"), o.text("kontoName"),
            o.liste("daten").objekte().map(::neueZeileLesen).also {
                if (it.isEmpty()) throw UngueltigeNachrichtException("Ein neuer Kontakt braucht mindestens eine Angabe.")
            },
            o.optWahr("favorit") ?: false,
            o.optZahl("fotoVon"),
        )
        "rohkontaktAendern" -> RohkontaktAendern(
            o.zahl("rohkontaktId"), o.zahl("erwarteteVersion"), o.optWahr("favorit"),
            o.optJSONArray("setzen")?.objekte()?.map { z ->
                GesetzteDatenzeile(z.zahl("datenId"), werteLesen(z.objekt("werte")), z.optWahr("primaer"))
            },
            o.optJSONArray("hinzufuegen")?.objekte()?.map(::neueZeileLesen),
            o.optJSONArray("entfernen")?.let { a -> (0 until a.length()).map { a.zahlAn(it) } },
            o.optZahl("fotoVon"),
        )
        "rohkontaktLoeschen" -> RohkontaktLoeschen(o.zahl("rohkontaktId"), o.zahl("erwarteteVersion"))
        "gruppeAnlegen" -> GruppeAnlegen(
            o.text("ref").also(::refPruefen), o.text("kontoTyp"), o.text("kontoName"), o.text("titel").also(::gruppentitelPruefen),
        )
        "gruppeUmbenennen" -> GruppeUmbenennen(o.zahl("gruppeId"), o.text("titel").also(::gruppentitelPruefen))
        "gruppeLoeschen" -> GruppeLoeschen(o.zahl("gruppeId"))
        else -> throw UngueltigeNachrichtException("Unbekannte Änderungsart „$art“.")
    }

    private fun refPruefen(ref: String) {
        if (ref.isEmpty() || ref.length > 64) throw UngueltigeNachrichtException("Ungültiger Verweis.")
    }

    private fun gruppentitelPruefen(titel: String) {
        if (titel.isBlank() || titel.length > 1024) throw UngueltigeNachrichtException("Ungültiger Gruppenname.")
    }

    private fun mimetypPruefen(mimetyp: String) {
        if (mimetyp.isEmpty() || mimetyp.length > 256) throw UngueltigeNachrichtException("Ungültiger MIME-Typ.")
    }

    private fun JSONObject.text(name: String): String =
        get(name) as? String ?: throw UngueltigeNachrichtException("„$name“ muss Text sein.")

    private fun JSONObject.anfrageId(): String = text("id").also {
        if (it.isEmpty() || it.length > 64) throw UngueltigeNachrichtException("Ungültige Anfrage-ID.")
    }

    private fun JSONObject.zahl(name: String): Long = ganzzahl(get(name), name)

    private fun JSONObject.optZahl(name: String): Long? = if (has(name) && !isNull(name)) zahl(name) else null

    private fun JSONObject.wahr(name: String): Boolean =
        get(name) as? Boolean ?: throw UngueltigeNachrichtException("„$name“ muss true oder false sein.")

    private fun JSONObject.optWahr(name: String): Boolean? = if (has(name) && !isNull(name)) wahr(name) else null

    private fun JSONObject.objekt(name: String): JSONObject =
        get(name) as? JSONObject ?: throw UngueltigeNachrichtException("„$name“ muss ein Objekt sein.")

    private fun JSONObject.liste(name: String): JSONArray =
        get(name) as? JSONArray ?: throw UngueltigeNachrichtException("„$name“ muss eine Liste sein.")

    private fun JSONArray.objekte(): List<JSONObject> = (0 until length()).map {
        get(it) as? JSONObject ?: throw UngueltigeNachrichtException("Listeneintrag muss ein Objekt sein.")
    }

    private fun JSONArray.zahlAn(index: Int): Long = ganzzahl(get(index), "Listeneintrag")

    private fun ganzzahl(wert: Any, name: String): Long = when (wert) {
        is Int -> wert.toLong()
        is Long -> wert
        is Number -> wert.toDouble().let { d ->
            if (d % 1.0 == 0.0 && d >= Long.MIN_VALUE && d <= Long.MAX_VALUE) d.toLong()
            else throw UngueltigeNachrichtException("„$name“ muss eine ganze Zahl sein.")
        }
        else -> throw UngueltigeNachrichtException("„$name“ muss eine ganze Zahl sein.")
    }
}
