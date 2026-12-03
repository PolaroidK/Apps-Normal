package de.solvex.plansync

import java.io.File

/**
 * Zugriff auf die gemeinsamen Vertragsdateien unter `project/plansync/docs/`. Sie werden von
 * Android, WebApp und Cloud Functions gelesen; siehe `project/plansync/docs/DATENFORMAT.md`.
 *
 * Die Dateien liegen außerhalb des Moduls, deshalb wird die Repository-Wurzel
 * vom Arbeitsverzeichnis aus gesucht. Findet der Test sie nicht, schlägt er
 * fehl – genau das soll passieren, wenn jemand die Verzeichnisse verschiebt,
 * ohne den Vertrag mitzunehmen.
 */
object TestVertrag {

    private val wurzel: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .firstOrNull { File(it, "project/plansync/contracts/schichtarten.json").isFile }
            ?: error("project/plansync/contracts/schichtarten.json wurde ausgehend von ${File("").absolutePath} nicht gefunden.")
    }

    fun schichtarten(): List<Map<String, String>> = objekteAus("schichtarten.json", "typen")

    fun arbeitszeitFaelle(): List<Map<String, String>> = objekteAus("arbeitszeit-faelle.json", "faelle")

    fun toleranzStunden(): Double {
        val text = datei("arbeitszeit-faelle.json").readText()
        val treffer = Regex(""""toleranzStunden"\s*:\s*([0-9.]+)""").find(text)
            ?: error("toleranzStunden fehlt in arbeitszeit-faelle.json")
        return treffer.groupValues[1].toDouble()
    }

    private fun datei(name: String) = File(wurzel, "project/plansync/contracts/$name")

    /**
     * Liest die flachen Objekte eines benannten Arrays. Die Vertragsdateien
     * sind bewusst einfach gehalten, damit dafür keine Bibliothek nötig ist.
     */
    private fun objekteAus(name: String, arrayName: String): List<Map<String, String>> {
        val text = datei(name).readText()
        val start = text.indexOf("\"$arrayName\"")
        require(start >= 0) { "Array $arrayName fehlt in $name" }
        val klammerAuf = text.indexOf('[', start)
        val klammerZu = text.indexOf(']', klammerAuf)
        require(klammerAuf >= 0 && klammerZu > klammerAuf) { "Array $arrayName ist in $name unvollständig" }
        val inhalt = text.substring(klammerAuf + 1, klammerZu)

        return Regex("""\{[^{}]*}""").findAll(inhalt).map { objekt ->
            Regex(""""([A-Za-z0-9_]+)"\s*:\s*(?:"([^"]*)"|(-?[0-9.]+))""")
                .findAll(objekt.value)
                .associate { eintrag ->
                    val (schluessel, textwert, zahlwert) = eintrag.destructured
                    schluessel to textwert.ifEmpty { zahlwert }
                }
        }.toList()
    }
}
