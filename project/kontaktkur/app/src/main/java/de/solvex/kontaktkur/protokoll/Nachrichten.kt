package de.solvex.kontaktkur.protokoll

/**
 * Nachrichten nach contracts/protokoll.json. Das Feld „typ“ unterscheidet die Nachrichten, „art“ die Änderungen.
 * Werte einer Datenzeile sind die Spalten data1 bis data14 als Text; null heißt „leer“.
 */
sealed interface Nachricht

data class Hallo(val protokoll: Int, val aeltesteGegenversion: Int, val programm: String) : Nachricht

data class Geraet(val name: String, val app: String, val android: String)

data class Koppeln(val code: String, val geraet: Geraet) : Nachricht

data class Gekoppelt(val geraeteId: String, val token: String, val rechner: String) : Nachricht

data class Anmelden(val geraeteId: String, val token: String, val geraet: Geraet) : Nachricht

data class Angemeldet(val rechner: String) : Nachricht

data class KontakteLesen(val id: String) : Nachricht

data class KontakteAntwort(val id: String, val konten: List<Konto>, val gruppen: List<Gruppe>, val rohkontakte: List<Rohkontakt>) : Nachricht

data class AenderungenAnwenden(val id: String, val aenderungen: List<Aenderung>) : Nachricht

enum class ErgebnisStatus(val text: String) { ANGEWENDET("angewendet"), KONFLIKT("konflikt") }

data class Ergebnis(
    val id: String,
    val status: ErgebnisStatus,
    val neueIds: Map<String, Long>? = null,
    val konflikte: List<Long>? = null,
    val gruppenKonflikte: List<Long>? = null,
) : Nachricht

data class Ping(val id: String) : Nachricht

data class Pong(val id: String) : Nachricht

enum class FehlerCode(val text: String) {
    PROTOKOLLVERSION("protokollversion"),
    NICHT_GEKOPPELT("nichtGekoppelt"),
    NICHT_ANGEMELDET("nichtAngemeldet"),
    UNGUELTIGER_CODE("ungueltigerCode"),
    BERECHTIGUNG_FEHLT("berechtigungFehlt"),
    KONTO_NICHT_BESCHREIBBAR("kontoNichtBeschreibbar"),
    UNGUELTIGE_NACHRICHT("ungueltigeNachricht"),
    INTERN("intern"),
}

data class Fehler(val code: FehlerCode, val meldung: String, val id: String? = null) : Nachricht

data class Konto(val kontoTyp: String, val kontoName: String, val anzeigename: String, val beschreibbar: Boolean)

/** Kontaktgruppe eines Kontos; [systemId] ist etwa „Contacts“ für „Meine Kontakte“ bei Google. */
data class Gruppe(val id: Long, val kontoTyp: String, val kontoName: String, val titel: String, val systemId: String?)

data class Datenzeile(val id: Long, val mimetyp: String, val werte: Map<String, String?>, val primaer: Boolean)

data class Rohkontakt(
    val id: Long,
    val kontaktId: Long,
    val kontoTyp: String,
    val kontoName: String,
    val version: Long,
    val favorit: Boolean,
    val fotoVorhanden: Boolean,
    val daten: List<Datenzeile>,
)

data class NeueDatenzeile(val mimetyp: String, val werte: Map<String, String?>, val primaer: Boolean = false)

data class GesetzteDatenzeile(val datenId: Long, val werte: Map<String, String?>, val primaer: Boolean? = null)

sealed interface Aenderung {
    /** Gewicht nach dem Vertrag: 1 plus die Zahl der Datenzeilen. */
    val gewicht: Int
}

data class RohkontaktAnlegen(
    val ref: String,
    val kontoTyp: String,
    val kontoName: String,
    val daten: List<NeueDatenzeile>,
    val favorit: Boolean = false,
    val fotoVon: Long? = null,
) : Aenderung {
    override val gewicht get() = 1 + daten.size
}

data class RohkontaktAendern(
    val rohkontaktId: Long,
    val erwarteteVersion: Long,
    val favorit: Boolean? = null,
    val setzen: List<GesetzteDatenzeile>? = null,
    val hinzufuegen: List<NeueDatenzeile>? = null,
    val entfernen: List<Long>? = null,
    val fotoVon: Long? = null,
) : Aenderung {
    override val gewicht get() = 1 + (setzen?.size ?: 0) + (hinzufuegen?.size ?: 0) + (entfernen?.size ?: 0)
}

data class RohkontaktLoeschen(val rohkontaktId: Long, val erwarteteVersion: Long) : Aenderung {
    override val gewicht get() = 1
}

/** Legt eine Gruppe an; das Ergebnis nennt unter [ref] ihre neue Kennung. */
data class GruppeAnlegen(val ref: String, val kontoTyp: String, val kontoName: String, val titel: String) : Aenderung {
    override val gewicht get() = 1
}

/** Benennt eine selbst angelegte Gruppe um. */
data class GruppeUmbenennen(val gruppeId: Long, val titel: String) : Aenderung {
    override val gewicht get() = 1
}

/** Löscht eine selbst angelegte Gruppe; die Kontakte bleiben, ihre Mitgliedschaft entfällt. */
data class GruppeLoeschen(val gruppeId: Long) : Aenderung {
    override val gewicht get() = 1
}
