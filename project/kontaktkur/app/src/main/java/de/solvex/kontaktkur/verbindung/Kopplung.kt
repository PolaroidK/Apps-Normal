package de.solvex.kontaktkur.verbindung

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import java.net.URLDecoder
import org.json.JSONArray
import org.json.JSONObject

/**
 * Ein PC mit Kontaktkur: Adressen, Port und Fingerabdruck seines Zertifikats aus dem QR-Code. Vor der ersten
 * Verbindung trägt er den Einmalcode, danach Geräte-ID und Token.
 */
data class Kopplung(
    val rechner: String,
    val hosts: List<String>,
    val port: Int,
    val fingerabdruck: String,
    val code: String? = null,
    val geraeteId: String? = null,
    val token: String? = null,
) {
    val gekoppelt: Boolean get() = geraeteId != null && token != null
}

/** Liest den Kopplungslink kontaktkur://koppeln?v=…&h=…&p=…&fp=…&c=…&n=… aus dem QR-Code oder einem Deep Link. */
object KopplungsLink {
    private val BASE64URL_22 = Regex("^[A-Za-z0-9_-]{22}$")
    private val BASE64URL_43 = Regex("^[A-Za-z0-9_-]{43}$")
    private val HOST = Regex("^[0-9A-Za-z.:\\[\\]-]{1,253}$")

    class UngueltigerLinkException(meldung: String) : Exception(meldung)

    /** Ergebnis: Kopplung mit Code oder Grund, warum der Link nicht passt. */
    fun lesen(link: String): Kopplung {
        val praefix = "kontaktkur://koppeln?"
        if (!link.startsWith(praefix)) throw UngueltigerLinkException("Das ist kein Kopplungscode von Kontaktkur.")
        val teile = link.substring(praefix.length).split('&').filter { it.isNotEmpty() }.associate { teil ->
            val gleich = teil.indexOf('=')
            if (gleich <= 0) throw UngueltigerLinkException("Der Kopplungscode ist beschädigt.")
            teil.substring(0, gleich) to URLDecoder.decode(teil.substring(gleich + 1), Charsets.UTF_8)
        }
        fun wert(name: String) = teile[name] ?: throw UngueltigerLinkException("Dem Kopplungscode fehlt „$name“.")
        val version = wert("v").toIntOrNull() ?: throw UngueltigerLinkException("Der Kopplungscode ist beschädigt.")
        if (version != de.solvex.kontaktkur.protokoll.ProtokollJson.VERSION) {
            throw UngueltigerLinkException(
                if (version > de.solvex.kontaktkur.protokoll.ProtokollJson.VERSION) "Kontaktkur auf dem PC ist neuer als diese App. Bitte die App aktualisieren."
                else "Kontaktkur auf dem PC ist älter als diese App. Bitte Kontaktkur auf dem PC aktualisieren.",
            )
        }
        val hosts = wert("h").split(',').map { it.trim() }.filter { it.isNotEmpty() }
        if (hosts.isEmpty() || hosts.any { !HOST.matches(it) }) throw UngueltigerLinkException("Der Kopplungscode nennt keine gültige Adresse.")
        val port = wert("p").toIntOrNull()?.takeIf { it in 1..65535 } ?: throw UngueltigerLinkException("Der Kopplungscode nennt keinen gültigen Port.")
        val fingerabdruck = wert("fp").takeIf { BASE64URL_43.matches(it) } ?: throw UngueltigerLinkException("Der Kopplungscode ist beschädigt.")
        val code = wert("c").takeIf { BASE64URL_22.matches(it) } ?: throw UngueltigerLinkException("Der Kopplungscode ist beschädigt.")
        val rechner = wert("n").take(128).ifBlank { "PC" }
        return Kopplung(rechner, hosts, port, fingerabdruck, code = code)
    }
}

/**
 * Speichert die Kopplung im privaten Speicher der App. Die Datei ist von der Android-Sicherung ausgenommen
 * (data_extraction_rules), damit das Gerätetoken das Gerät nie verlässt.
 */
class Kopplungsspeicher(context: Context) {
    private val speicher: SharedPreferences = context.getSharedPreferences(DATEI, Context.MODE_PRIVATE)

    fun laden(): Kopplung? = speicher.getString(SCHLUESSEL, null)?.let { text ->
        runCatching {
            val o = JSONObject(text)
            val hosts = o.getJSONArray("hosts")
            Kopplung(
                rechner = o.getString("rechner"),
                hosts = (0 until hosts.length()).map { hosts.getString(it) },
                port = o.getInt("port"),
                fingerabdruck = o.getString("fingerabdruck"),
                code = o.optString("code").ifEmpty { null },
                geraeteId = o.optString("geraeteId").ifEmpty { null },
                token = o.optString("token").ifEmpty { null },
            )
        }.getOrNull()
    }

    fun speichern(kopplung: Kopplung) {
        val o = JSONObject()
            .put("rechner", kopplung.rechner)
            .put("hosts", JSONArray(kopplung.hosts))
            .put("port", kopplung.port)
            .put("fingerabdruck", kopplung.fingerabdruck)
        kopplung.code?.let { o.put("code", it) }
        kopplung.geraeteId?.let { o.put("geraeteId", it) }
        kopplung.token?.let { o.put("token", it) }
        speicher.edit(commit = true) { putString(SCHLUESSEL, o.toString()) }
    }

    fun entfernen() = speicher.edit(commit = true) { remove(SCHLUESSEL).remove(HALTEN) }

    /** Ob die Verbindung gehalten werden soll; nur „Trennen“ schaltet das ab, Verbinden und Koppeln wieder an. */
    var halten: Boolean
        get() = speicher.getBoolean(HALTEN, true)
        set(wert) = speicher.edit(commit = true) { putBoolean(HALTEN, wert) }

    private companion object {
        const val DATEI = "kopplung"
        const val SCHLUESSEL = "pc"
        const val HALTEN = "halten"
    }
}
