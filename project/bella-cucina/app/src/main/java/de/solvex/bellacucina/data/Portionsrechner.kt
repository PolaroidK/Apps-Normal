package de.solvex.bellacucina.data

import java.math.BigDecimal
import java.math.RoundingMode

/** Skaliert führende Mengen, niemals Temperaturen, Zeiten oder Packungsgrößen im Resttext. */
object Portionsrechner {
    private val brueche = mapOf('¼' to 0.25, '½' to 0.5, '¾' to 0.75,
        '⅐' to 1.0 / 7, '⅑' to 1.0 / 9, '⅒' to 0.1,
        '⅓' to 1.0 / 3, '⅔' to 2.0 / 3, '⅕' to 0.2, '⅖' to 0.4,
        '⅗' to 0.6, '⅘' to 0.8, '⅙' to 1.0 / 6, '⅚' to 5.0 / 6,
        '⅛' to 0.125, '⅜' to 0.375, '⅝' to 0.625, '⅞' to 0.875)
    private val zahl = "(?:\\d+\\s+\\d+\\s*/\\s*\\d+|\\d+\\s*/\\s*\\d+|\\d*\\s*[${brueche.keys.joinToString("")}]|\\d+(?:[.,]\\d+)?)"
    private val menge = Regex("^(\\s*(?:(?:ca\\.?|circa|etwa)\\s+)?)(" + zahl +
        ")(?:\\s*([–—-]|bis)\\s*(" + zahl + "))?(.*)$", RegexOption.IGNORE_CASE)

    fun rezept(basis: Rezept, portionen: Int): Rezept {
        require(portionen > 0 && basis.portionen > 0)
        if (portionen == basis.portionen) return basis
        return basis.copy(portionen = portionen,
            zutaten = basis.zutaten.map { zutat(it, basis.portionen, portionen) },
            zubereitungZutaten = basis.zubereitungZutaten.map { schritt ->
                schritt.map { zutat(it, basis.portionen, portionen) }
            })
    }

    fun zutat(text: String, basis: Int, ziel: Int): String {
        require(basis > 0 && ziel > 0)
        if (basis == ziel || text.trimStart().startsWith("[[GRUPPE]]")) return text
        val treffer = menge.matchEntire(text) ?: return text
        val erste = wert(treffer.groupValues[2]) ?: return text
        val faktor = ziel.toDouble() / basis
        val bereich = treffer.groupValues[4].takeIf { it.isNotEmpty() }?.let { wert(it) ?: return text }
        val rest = treffer.groupValues[5]
        // Keine Artikelnummern, Dezimalfragmente oder reine Nummern vor Satzzeichen umdeuten.
        if (rest.startsWith("/") || rest.startsWith(",") || rest.startsWith(".")) return text
        val zweite = bereich?.let { "–${format(it * faktor)}" }.orEmpty()
        return treffer.groupValues[1] + format(erste * faktor) + zweite + rest
    }

    private fun wert(text: String): Double? {
        val roh = text.trim()
        brueche[roh.lastOrNull()]?.let { bruch ->
            val ganz = roh.dropLast(1).trim().ifEmpty { "0" }.toDoubleOrNull() ?: return null
            return ganz + bruch
        }
        if ('/' in roh) {
            val teile = roh.split('/').map { it.trim() }
            if (teile.size != 2) return null
            val links = teile[0].split(Regex("\\s+"))
            val nenner = teile[1].toDoubleOrNull()?.takeIf { it > 0 } ?: return null
            val zaehler = links.last().toDoubleOrNull() ?: return null
            val ganz = if (links.size == 2) links[0].toDoubleOrNull() ?: return null else 0.0
            return ganz + zaehler / nenner
        }
        return roh.replace(',', '.').toDoubleOrNull()
    }

    private fun format(wert: Double) = BigDecimal.valueOf(wert).setScale(3, RoundingMode.HALF_UP)
        .stripTrailingZeros().toPlainString().replace('.', ',')
}
