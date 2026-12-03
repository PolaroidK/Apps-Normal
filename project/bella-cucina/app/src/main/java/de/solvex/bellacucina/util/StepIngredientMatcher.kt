package de.solvex.bellacucina.util

import java.util.Locale

/**
 * Ermittelt, welche Zutaten zu einem Zubereitungsschritt gehören.
 *
 * ## Wann diese Heuristik überhaupt läuft
 *
 * Vorrang hat **immer** die gespeicherte Zuordnung im Feld `zubereitungZutaten`.
 * Alle Rezepte, die über den Import-Endpunkt entstehen, bringen sie mit, und sie
 * lässt sich in der WebApp von Hand nachbessern. Erst wenn ein Schritt **keine**
 * gespeicherte Zuordnung hat, wird geraten – das betrifft Rezepte aus der Zeit vor
 * dem Import-Endpunkt.
 *
 * Wer hier etwas verbessern will, sollte zuerst prüfen, ob es nicht besser ist, die
 * Zuordnung des betroffenen Rezepts in der WebApp zu korrigieren: das Ergebnis ist
 * dann für alle Geräte richtig und dauerhaft, statt bei jedem Öffnen neu geschätzt.
 *
 * ## Wie geraten wird
 *
 * In dieser Reihenfolge:
 * 1. Nennt der Schritt eine Zutatengruppe ("Für den Teig alles verkneten"), gehören
 *    die Zutaten dieser Gruppe dazu.
 * 2. Sonst werden Zutaten bewertet, deren Bezeichnung oder Wortstamm im Schritt
 *    vorkommt ([enthaeltBegriff]), gewichtet nach Trefferqualität.
 * 3. Findet sich nichts, wird aus der Reihenfolge geschlossen: Rezepte nennen
 *    Zutaten meist in der Reihenfolge, in der sie verarbeitet werden.
 *
 * Bereits gezeigte Zutaten werden nicht wiederholt, außer der Schritt nennt sie
 * ausdrücklich erneut – sonst stünde das Mehl in jedem Backschritt.
 *
 * Reine Vorbereitungshinweise ("Ofen auf 180 Grad vorheizen") bekommen bewusst
 * keine Zutaten.
 *
 * Die Länge dieser Datei ist der Preis dafür, ohne Sprachmodell zu arbeiten. Sie
 * kostet nichts im Betrieb: sie läuft nur lokal und nur für den Altbestand.
 */
object StepIngredientMatcher {
    private const val GROUP_PREFIX = "[[GRUPPE]]"

    /**
     * Zutaten für einen Schritt.
     *
     * @param zubereitungZutaten Die gespeicherte Zuordnung. Ist der Eintrag für den
     *   Schritt vorhanden und nicht leer, wird nicht geraten.
     */
    fun zutatenFuerSchritt(
        schrittIndex: Int,
        zubereitung: List<String>,
        zutaten: List<String>,
        zubereitungZutaten: List<List<String>> = emptyList()
    ): List<String> {
        if (schrittIndex !in zubereitung.indices) return emptyList()

        val bereitsVerwendet = mutableSetOf<String>()
        repeat(schrittIndex) { index ->
            val vorherigeZutaten = zutatenFuerSchrittIntern(
                schrittIndex = index,
                zubereitung = zubereitung,
                zutaten = zutaten,
                gespeicherteSchrittZutaten = zubereitungZutaten.getOrNull(index).orEmpty(),
                bereitsVerwendet = bereitsVerwendet
            )
            bereitsVerwendet.addAll(vorherigeZutaten.map { it.ingredientInstanceKey() })
        }

        return zutatenFuerSchrittIntern(
            schrittIndex = schrittIndex,
            zubereitung = zubereitung,
            zutaten = zutaten,
            gespeicherteSchrittZutaten = zubereitungZutaten.getOrNull(schrittIndex).orEmpty(),
            bereitsVerwendet = bereitsVerwendet
        )
    }

    private fun zutatenFuerSchrittIntern(
        schrittIndex: Int,
        zubereitung: List<String>,
        zutaten: List<String>,
        gespeicherteSchrittZutaten: List<String>,
        bereitsVerwendet: Set<String>
    ): List<String> {
        val schritt = zubereitung[schrittIndex]
        val gespeicherteZutaten = gespeicherteSchrittZutaten.filterNot { it.isIngredientGroup() }

        // Eine gespeicherte Zuordnung ist eine Aussage und wird unverändert
        // übernommen - auch wenn dieselbe Zutat schon in einem früheren Schritt
        // stand. Wer "Öl zum Anbraten" bewusst zweimal zuordnet, weil zweimal
        // angebraten wird, soll es zweimal sehen.
        //
        // Bis Juli 2026 lief die Wiederholungsfilterung unten auch über gespeicherte
        // Zuordnungen. Damit setzte die Schätzung sich über eine ausdrückliche
        // Angabe hinweg: eine in der WebApp korrigierte Zuordnung wurde in der App
        // teilweise wieder ausgeblendet.
        if (gespeicherteZutaten.isNotEmpty()) {
            return gespeicherteZutaten.distinctBy { it.ingredientInstanceKey() }
        }

        // Ohne gespeicherte Zuordnung wird geschätzt - und nur dann ist die
        // Wiederholungsfilterung sinnvoll: sonst stünde das Mehl in jedem
        // Backschritt, weil der Text es beiläufig erwähnt.
        return automatischGefundeneZutaten(
            schrittIndex = schrittIndex,
            zubereitung = zubereitung,
            zutaten = zutaten,
            bereitsVerwendet = bereitsVerwendet
        )
            .filterNot { it.isIngredientGroup() }
            .filter { zutat ->
                val wurdeBereitsGezeigt = zutat.ingredientInstanceKey() in bereitsVerwendet
                !wurdeBereitsGezeigt || zutatPasstZuSchritt(zutat, schritt)
            }
            .distinctBy { it.ingredientInstanceKey() }
    }

    private fun automatischGefundeneZutaten(
        schrittIndex: Int,
        zubereitung: List<String>,
        zutaten: List<String>,
        bereitsVerwendet: Set<String>
    ): List<String> {
        val schritt = zubereitung[schrittIndex]
        if (schritt.istNurVorbereitungsHinweis()) return emptyList()

        val gruppenZutaten = zutaten
            .ingredientGroups()
            .filter { it.name.isNotBlank() && it.name.passtZuSchrittGruppe(schritt) }
            .flatMap { it.zutaten }

        if (gruppenZutaten.isNotEmpty()) {
            return gruppenZutaten.filter { it.ingredientInstanceKey() !in bereitsVerwendet }
        }

        val eintraege = zutaten.ingredientEntries()
        return automatischAusReihenfolge(
            schrittIndex = schrittIndex,
            zubereitung = zubereitung,
            zutaten = eintraege,
            bereitsVerwendet = bereitsVerwendet
        ).ifEmpty {
            eintraege
                .filter { it.text.ingredientInstanceKey() !in bereitsVerwendet && zutatPasstZuSchritt(it.text, schritt) }
                .map { it.text }
        }
    }

    private fun automatischAusReihenfolge(
        schrittIndex: Int,
        zubereitung: List<String>,
        zutaten: List<IngredientEntry>,
        bereitsVerwendet: Set<String>
    ): List<String> {
        val schritt = zubereitung[schrittIndex]
        val aktuelleTeile = schritt.recipeParts()
        val ersterFreierIndex = zutaten
            .firstOrNull { it.text.ingredientInstanceKey() !in bereitsVerwendet }
            ?.index
            ?: return emptyList()

        if (aktuelleTeile.isNotEmpty() && !schritt.beschreibtAlleZutatenFuerEinenTeil()) {
            val hatUnverbrauchtenZutatenanker = zutaten
                .asSequence()
                .filter { it.index >= ersterFreierIndex }
                .filter { it.text.ingredientInstanceKey() !in bereitsVerwendet }
                .any { entry -> aktuelleTeile.any { part -> entry.profileScore(part) >= 2 } }
            if (!hatUnverbrauchtenZutatenanker) return emptyList()
        }

        val naechsterBlockStart = naechsterStarkerZutatenStart(
            abSchritt = schrittIndex + 1,
            zubereitung = zubereitung,
            zutaten = zutaten,
            bereitsVerwendet = bereitsVerwendet,
            abZutatIndex = ersterFreierIndex,
            ignorierteTeile = aktuelleTeile
        )

        if (schritt.beschreibtAlleZutatenFuerEinenTeil()) {
            if (naechsterBlockStart != null && naechsterBlockStart > ersterFreierIndex) {
                return zutaten
                    .filter { it.index in ersterFreierIndex until naechsterBlockStart }
                    .filter { it.text.ingredientInstanceKey() !in bereitsVerwendet }
                    .map { it.text }
            }
            return zutaten
                .dropWhile { it.index < ersterFreierIndex }
                .filter { it.text.ingredientInstanceKey() !in bereitsVerwendet }
                .map { it.text }
        }

        val bewertungen = zutaten.matchRatings(
            schritt = schritt,
            bereitsVerwendet = bereitsVerwendet,
            abZutatIndex = ersterFreierIndex
        )
        val starkerBereich = bewertungen
            .filter { it.score >= 2 }
            .takeIf { it.isNotEmpty() }
            ?: return emptyList()
        val bereichStart = starkerBereich.minOf { it.entry.index }
        val bereichLimit = naechsterBlockStart ?: Int.MAX_VALUE
        val bereichEnde = bewertungen
            .filter { it.entry.index in bereichStart until bereichLimit }
            .maxOfOrNull { it.entry.index }
            ?: starkerBereich.maxOf { it.entry.index }

        if (!schritt.istTeilZubereitungsschritt() && bereichEnde - bereichStart > 2) {
            return bewertungen
                .filter { it.entry.index in bereichStart..bereichEnde && it.score > 0 }
                .map { it.entry.text }
        }

        return zutaten
            .filter { it.index in bereichStart..bereichEnde }
            .filter { it.text.ingredientInstanceKey() !in bereitsVerwendet }
            .map { it.text }
    }

    private fun naechsterStarkerZutatenStart(
        abSchritt: Int,
        zubereitung: List<String>,
        zutaten: List<IngredientEntry>,
        bereitsVerwendet: Set<String>,
        abZutatIndex: Int,
        ignorierteTeile: Set<RecipePart> = emptySet()
    ): Int? {
        for (index in abSchritt..zubereitung.lastIndex) {
            if (zubereitung[index].istNurVorbereitungsHinweis()) continue

            val profilStart = zubereitung[index]
                .recipeParts()
                .filter { it !in ignorierteTeile }
                .mapNotNull { part ->
                    zutaten
                        .asSequence()
                        .filter { it.index >= abZutatIndex }
                        .filter { it.text.ingredientInstanceKey() !in bereitsVerwendet }
                        .firstOrNull { it.profileScore(part) >= 3 }
                        ?.index
                }
                .minOrNull()
            if (profilStart != null) return profilStart

            val start = zutaten
                .matchRatings(
                    schritt = zubereitung[index],
                    bereitsVerwendet = bereitsVerwendet,
                    abZutatIndex = abZutatIndex
                )
                .filter { it.score >= 2 }
                .minOfOrNull { it.entry.index }
            if (start != null) return start
        }
        return null
    }

    private fun List<IngredientEntry>.matchRatings(
        schritt: String,
        bereitsVerwendet: Set<String>,
        abZutatIndex: Int
    ): List<IngredientMatch> {
        val nameCounts = groupingBy { it.nameKey }.eachCount()

        return asSequence()
            .filter { it.index >= abZutatIndex }
            .filter { it.text.ingredientInstanceKey() !in bereitsVerwendet }
            .map { entry ->
                IngredientMatch(
                    entry = entry,
                    score = ingredientMatchScore(
                        zutat = entry,
                        schritt = schritt,
                        nameIstMehrfachVorhanden = (nameCounts[entry.nameKey] ?: 0) > 1
                    )
                )
            }
            .filter { it.score > 0 }
            .toList()
    }

    /**
     * Die Kernregel des Abgleichs: kommt ein Suchbegriff im Schritt vor?
     *
     * Zwei Wege, weil Rezepttexte zusammengesetzte Woerter anders schreiben als die
     * Zutatenliste:
     * 1. als eigenes Wort oder als Wortgruppe ("Mehl", "gemahlene Mandeln"),
     * 2. als Teilkette im leerzeichenfreien Text - damit "Zitronenschale" auch
     *    "Zitronen schale" trifft. Erst ab vier Zeichen, weil kuerzere Ketten
     *    zufaellig in anderen Woertern stecken ("ei" in "Eiweiss", "einfetten").
     *
     * Diese Regel lag dreimal identisch im Code: in ingredientMatchScore, in
     * passtZuSchrittGruppe und in zutatPasstZuSchritt. Wer die Schwelle aendert,
     * soll das an einer Stelle tun.
     */
    private fun String.enthaeltBegriff(term: String): Boolean {
        val kompakt = term.replace(" ", "")
        return containsWordOrPhrase(term) ||
            (kompakt.length >= 4 && replace(" ", "").contains(kompakt))
    }

    private fun ingredientMatchScore(
        zutat: IngredientEntry,
        schritt: String,
        nameIstMehrfachVorhanden: Boolean
    ): Int {
        val schrittNorm = schritt.normalizedForIngredientMatch()
        if (zutat.wirdImSchrittNurBeiseiteGestellt(schrittNorm)) return 0
        val profileScore = schritt.recipeParts()
            .maxOfOrNull { part -> zutat.profileScore(part) }
            ?: 0
        if (zutat.nameNorm.length >= 4 && schrittNorm.containsWordOrPhrase(zutat.nameNorm)) {
            return maxOf(
                profileScore,
                if (zutat.nameNorm in weicheMehrfachZutaten && nameIstMehrfachVorhanden) 1 else 4
            )
        }

        var score = profileScore
        zutat.matchTerms.forEach { term ->
            if (schrittNorm.enthaeltBegriff(term)) {
                val termScore = when {
                    term in kurzeZutatenWoerter -> 1
                    term in weicheMehrfachZutaten && nameIstMehrfachVorhanden -> 1
                    term.length >= 4 -> 3
                    else -> 2
                }
                score = maxOf(score, termScore)
            }
        }

        return score
    }

    private fun String.recipeParts(): Set<RecipePart> {
        val normalized = normalizedForIngredientMatch()
        val parktEiweissNur =
            normalized.contains("beiseite") &&
                normalized.containsAny("eiweiss", "eiweisse") &&
                !normalized.containsAny("steif schlagen", "eischnee", "baiser")

        return buildSet {
            if (normalized.containsAny("teig", "boden", "biskuit", "knete", "muerbteig")) add(RecipePart.TEIG)
            if (normalized.containsAny("creme", "fuellung", "füllung", "masse", "quarkmasse")) add(RecipePart.CREME)
            if (!parktEiweissNur && normalized.containsAny("baiser", "eischnee", "eiweiss", "eiweisse")) {
                add(RecipePart.BAISER)
            }
            if (normalized.containsAny("sauce", "sosse", "soße", "bechamel", "sugo")) add(RecipePart.SAUCE)
            if (normalized.containsAny("belag", "belegen", "topping", "streusel", "haube")) add(RecipePart.BELAG)
            if (normalized.containsAny("marinade", "marinieren")) add(RecipePart.MARINADE)
        }
    }

    private fun IngredientEntry.profileScore(part: RecipePart): Int {
        val profile = ingredientProfiles[part] ?: return 0
        return when {
            profile.strong.any { term -> matchesIngredientProfileTerm(term) } -> 3
            profile.medium.any { term -> matchesIngredientProfileTerm(term) } -> 2
            profile.weak.any { term -> matchesIngredientProfileTerm(term) } -> 1
            else -> 0
        }
    }

    private fun IngredientEntry.matchesIngredientProfileTerm(term: String): Boolean =
        term in matchTerms || (term.length >= 4 && nameNorm.contains(term))

    private fun IngredientEntry.wirdImSchrittNurBeiseiteGestellt(schrittNorm: String): Boolean {
        if ("beiseite" !in schrittNorm) return false
        if (schrittNorm.containsAny("steif schlagen", "eischnee", "baiser")) return false
        return matchTerms.any { it == "eiweiss" } &&
            (schrittNorm.contains("eiweiss") || schrittNorm.contains("eiweisse"))
    }

    private fun List<String>.ingredientGroups(): List<IngredientGroup> {
        val groups = mutableListOf<IngredientGroup>()
        var groupName = ""
        val groupIngredients = mutableListOf<String>()

        fun flushGroup() {
            if (groupName.isNotBlank() || groupIngredients.isNotEmpty()) {
                groups += IngredientGroup(groupName, groupIngredients.toList())
            }
            groupIngredients.clear()
        }

        forEach { entry ->
            if (entry.isIngredientGroup()) {
                flushGroup()
                groupName = entry.removePrefix(GROUP_PREFIX).trim()
            } else {
                groupIngredients += entry
            }
        }
        flushGroup()

        return groups
    }

    private fun List<String>.ingredientEntries(): List<IngredientEntry> =
        filterNot { it.isIngredientGroup() }
            .mapIndexed { index, text ->
                val name = text.ingredientName()
                val nameNorm = name.normalizedForIngredientMatch()
                IngredientEntry(
                    index = index,
                    text = text,
                    nameNorm = nameNorm,
                    nameKey = nameNorm,
                    matchTerms = nameNorm.ingredientMatchTerms()
                )
            }

    private fun String.passtZuSchrittGruppe(schritt: String): Boolean {
        val schrittNorm = schritt.normalizedForIngredientMatch()
        return groupMatchTerms().any { schrittNorm.enthaeltBegriff(it) }
    }

    private fun String.groupMatchTerms(): Set<String> {
        val normalized = normalizedForIngredientMatch()
        val withoutIntro = normalized
            .replace(Regex("""^fuer\s+(den|die|das|der|dem|ein|eine|einen)?\s*"""), "")
            .trim()

        return buildSet {
            add(normalized)
            add(withoutIntro)
            withoutIntro
                .split(" ")
                .filter { it.length >= 4 && it !in groupStopWords }
                .forEach { add(it) }
        }.filter { it.length >= 4 }.toSet()
    }

    private fun String.ingredientMatchTerms(): Set<String> {
        val words = split(" ").filter { it.isNotBlank() && it !in ingredientDescriptorWords }

        return buildSet {
            words.forEach { word ->
                add(word)
                word.stemmedIngredientVariants().forEach { add(it) }
                commonIngredientRoots
                    .filter { root -> word.contains(root) }
                    .filter { root -> root != "ei" || word in setOf("ei", "eier") }
                    .forEach { add(it) }
            }
        }.filter { it.length >= 2 }.toSet()
    }

    private fun String.stemmedIngredientVariants(): Set<String> =
        buildSet {
            add(this@stemmedIngredientVariants)
            listOf("en", "er", "es", "e", "n", "s").forEach { suffix ->
                if (length - suffix.length >= 3 && endsWith(suffix)) {
                    add(removeSuffix(suffix))
                }
            }
        }

    private fun zutatPasstZuSchritt(zutat: String, schritt: String): Boolean {
        val schrittNorm = schritt.normalizedForIngredientMatch()
        val nameNorm = zutat.ingredientName().normalizedForIngredientMatch()

        if (nameNorm.length >= 3 && schrittNorm.containsWordOrPhrase(nameNorm)) return true

        return nameNorm
            .ingredientMatchTerms()
            .filter { it.length >= 3 || it in kurzeZutatenWoerter }
            .any { schrittNorm.enthaeltBegriff(it) }
    }

    private fun String.beschreibtAlleZutatenFuerEinenTeil(): Boolean {
        val normalized = normalizedForIngredientMatch()
        return Regex("""\b(alle|saemtliche)\s+zutaten\b""").containsMatchIn(normalized) ||
            Regex("""\b(teigzutaten|cremezutaten|fuellungszutaten)\b""").containsMatchIn(normalized)
    }

    private fun String.istTeilZubereitungsschritt(): Boolean {
        val normalized = normalizedForIngredientMatch()
        return normalized.containsAny(
            "fuer den",
            "fuer die",
            "fuer das",
            "creme",
            "fuellung",
            "masse",
            "teig",
            "baiser",
            "eischnee",
            "verruehren",
            "unterruehren",
            "dazugeben",
            "verkneten",
            "steif schlagen",
            "schaumig schlagen"
        )
    }

    private fun String.istNurVorbereitungsHinweis(): Boolean {
        val normalized = normalizedForIngredientMatch()
        if (!normalized.contains("vorbereiten")) return false

        return !normalized.containsAny(
            "aufschlagen",
            "dazugeben",
            "einruehren",
            "kneten",
            "mischen",
            "ruehren",
            "schlagen",
            "steif schlagen",
            "unterruehren",
            "vermengen",
            "verruehren"
        )
    }

    private fun String.ingredientName(): String {
        val amountPrefix = Regex(
            pattern = """^\s*(?:ca\.?\s*)?(?:\d+(?:[.,]\d+)?|\d+/\d+|[¼½¾⅓⅔])\s*(?:-\s*(?:\d+(?:[.,]\d+)?|\d+/\d+))?\s*(?:g|kg|ml|l|el|tl|prise|prisen|packung|päckchen|dose|dosen|glas|gläser|stück|st|bund|zehe|zehen|scheibe|scheiben|becher|tasse|tassen)?\.?\s*""",
            option = RegexOption.IGNORE_CASE
        )
        return replace(amountPrefix, "").trim().ifBlank { this.trim() }
    }

    private fun String.ingredientInstanceKey(): String = normalizedForIngredientMatch()

    private fun String.normalizedForIngredientMatch(): String =
        lowercase(Locale.GERMAN)
            .replace("ä", "ae")
            .replace("ö", "oe")
            .replace("ü", "ue")
            .replace("ß", "ss")
            .replace("é", "e")
            .replace("è", "e")
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()

    private fun String.containsWordOrPhrase(term: String): Boolean =
        Regex("""(^|\s)${Regex.escape(term)}(\s|$)""").containsMatchIn(this)

    private fun String.containsAny(vararg terms: String): Boolean =
        terms.any { contains(it) }

    private fun String.isIngredientGroup(): Boolean = startsWith(GROUP_PREFIX)

    private data class IngredientGroup(
        val name: String,
        val zutaten: List<String>
    )

    private data class IngredientEntry(
        val index: Int,
        val text: String,
        val nameNorm: String,
        val nameKey: String,
        val matchTerms: Set<String>
    )

    private data class IngredientMatch(
        val entry: IngredientEntry,
        val score: Int
    )

    private enum class RecipePart {
        TEIG,
        CREME,
        BAISER,
        SAUCE,
        BELAG,
        MARINADE
    }

    private data class IngredientProfile(
        val strong: Set<String>,
        val medium: Set<String> = emptySet(),
        val weak: Set<String> = emptySet()
    )

    private val kurzeZutatenWoerter = setOf("ei", "oel", "öl")

    private val weicheMehrfachZutaten = setOf("ei", "oel", "zucker")

    private val commonIngredientRoots = setOf(
        "apfel",
        "backpulver",
        "butter",
        "creme",
        "ei",
        "eigelb",
        "eiweiss",
        "essig",
        "fleisch",
        "frischkaese",
        "gelatine",
        "gemuese",
        "hefe",
        "honig",
        "kaese",
        "kartoffel",
        "knoblauch",
        "kraeuter",
        "mehl",
        "milch",
        "mozzarella",
        "oel",
        "parmesan",
        "pfeffer",
        "puddingpulver",
        "quark",
        "sahne",
        "salz",
        "schmand",
        "senf",
        "soja",
        "streusel",
        "tomate",
        "tomaten",
        "wasser",
        "zimt",
        "zitrone",
        "zwiebel",
        "zucker"
    )

    private val ingredientProfiles = mapOf(
        RecipePart.TEIG to IngredientProfile(
            strong = setOf("mehl", "backpulver", "hefe"),
            medium = setOf("butter", "margarine", "ei", "quark", "milch", "wasser", "oel"),
            weak = setOf("zucker", "salz")
        ),
        RecipePart.CREME to IngredientProfile(
            strong = setOf("quark", "schmand", "sahne", "frischkaese", "puddingpulver", "gelatine"),
            medium = setOf("milch", "eigelb", "ei", "butter", "creme"),
            weak = setOf("zucker", "salz", "zitrone")
        ),
        RecipePart.BAISER to IngredientProfile(
            strong = setOf("eiweiss"),
            medium = setOf("zucker"),
            weak = setOf("salz", "zitrone")
        ),
        RecipePart.SAUCE to IngredientProfile(
            strong = setOf("tomate", "tomaten", "sugo", "bechamel"),
            medium = setOf("zwiebel", "knoblauch", "sahne", "milch", "butter", "mehl", "bruehe"),
            weak = setOf("salz", "pfeffer", "oel", "kraeuter", "zucker")
        ),
        RecipePart.BELAG to IngredientProfile(
            strong = setOf("kaese", "mozzarella", "parmesan", "streusel", "apfel", "gemuese"),
            medium = setOf("tomate", "tomaten", "sahne", "quark", "butter"),
            weak = setOf("zucker", "salz", "pfeffer", "oel")
        ),
        RecipePart.MARINADE to IngredientProfile(
            strong = setOf("essig", "soja", "senf", "honig", "zitrone"),
            medium = setOf("oel", "knoblauch", "kraeuter"),
            weak = setOf("salz", "pfeffer", "zucker")
        )
    )

    private val ingredientDescriptorWords = setOf(
        "frisch",
        "frische",
        "frischer",
        "gehackt",
        "gehackte",
        "gerieben",
        "geriebene",
        "gross",
        "grosse",
        "grosses",
        "kalt",
        "kalte",
        "klein",
        "kleine",
        "mittelgross",
        "mittelgrosse",
        "mittelgrosses",
        "optional"
    )

    private val groupStopWords = setOf(
        "alle",
        "das",
        "dem",
        "den",
        "der",
        "die",
        "ein",
        "eine",
        "einen",
        "fuer",
        "mit",
        "ohne",
        "und",
        "zutaten"
    )
}
