package de.solvex.bellacucina.funktionen.zutatenabgleich

import de.solvex.bellacucina.util.*
import org.junit.Assert.assertEquals
import org.junit.Test

class StepIngredientMatcherTest {

    @Test
    fun kaesekuchenNutztZutatenbloeckeUndWiederholtTeigNicht() {
        val zutaten = listOf(
            "[[GRUPPE]] Für den Teig",
            "270 g Weizenmehl",
            "70 g Zucker",
            "130 g Butter kalt",
            "1 Mittelgroßes Ei",
            "1 TL Backpulver",
            "[[GRUPPE]] Für die Creme",
            "500 g Magerquark",
            "250 g Sahnequark",
            "3 Mittelgroße Eigelb",
            "140 g Zucker",
            "2 Päckchen Vanillepuddingpulver",
            "150 ml Sonnenblumenöl",
            "400 ml Milch",
            "[[GRUPPE]] Für den Baiser",
            "3 Mittelgroße Eiweiß",
            "90 g Zucker"
        )
        val zubereitung = listOf(
            "Alle Zutaten für den Teig verkneten. Zu einer Kugel formen und in Folie gewickelt ca. 30 Minuten kühlstellen.",
            "Für die Quarkcreme die Eier sauber trennen. Eiweiße beiseite stellen. Den Zucker mit den Eigelben schaumig schlagen. Quark, Schmand und Puddingpulver dazugeben. Zuletzt Milch und Öl unterrühren.",
            "Springform fetten und mit Mehl bestäuben. Etwa zwei Drittel des Mürbteigs ausrollen. Aus dem restlichen Teig eine lange Rolle formen.",
            "Quarkmasse auf den Boden gießen. Kuchen etwa 55 Minuten backen. Gegen Ende der Backzeit den Eischnee vorbereiten.",
            "Dafür Eiweiße in einer sauberen Schüssel steif schlagen, Zucker dabei nach und nach einrieseln lassen. Eischnee auf dem Kuchen verteilen und Wellen formen. Kuchen inklusive der Baiserhaube noch einmal backen."
        )

        assertEquals(
            listOf(
                "270 g Weizenmehl",
                "70 g Zucker",
                "130 g Butter kalt",
                "1 Mittelgroßes Ei",
                "1 TL Backpulver"
            ),
            StepIngredientMatcher.zutatenFuerSchritt(0, zubereitung, zutaten)
        )
        assertEquals(
            listOf(
                "500 g Magerquark",
                "250 g Sahnequark",
                "3 Mittelgroße Eigelb",
                "140 g Zucker",
                "2 Päckchen Vanillepuddingpulver",
                "150 ml Sonnenblumenöl",
                "400 ml Milch"
            ),
            StepIngredientMatcher.zutatenFuerSchritt(1, zubereitung, zutaten)
        )
        assertEquals(
            emptyList<String>(),
            StepIngredientMatcher.zutatenFuerSchritt(2, zubereitung, zutaten)
        )
        assertEquals(
            listOf("3 Mittelgroße Eiweiß", "90 g Zucker"),
            StepIngredientMatcher.zutatenFuerSchritt(4, zubereitung, zutaten)
        )
    }

    @Test
    fun kaesekuchenErkenntZutatenbloeckeAuchOhneGruppenmarker() {
        val zutaten = listOf(
            "270 g Weizenmehl",
            "70 g Zucker",
            "130 g Butter kalt",
            "1 Mittelgroßes Ei",
            "1 TL Backpulver",
            "500 g Magerquark",
            "250 g Sahnequark",
            "3 Mittelgroße Eigelb",
            "140 g Zucker",
            "2 Päckchen Vanillepuddingpulver",
            "150 ml Sonnenblumenöl",
            "400 ml Milch",
            "3 Mittelgroße Eiweiß",
            "90 g Zucker"
        )
        val zubereitung = listOf(
            "Alle Zutaten für den Teig verkneten. Zu einer Kugel formen und in Folie gewickelt ca. 30 Minuten kühlstellen.",
            "Für die Quarkcreme die Eier sauber trennen. Eiweiße beiseite stellen. Den Zucker mit den Eigelben schaumig schlagen. Quark, Schmand und Puddingpulver dazugeben. Zuletzt Milch und Öl unterrühren.",
            "Springform fetten und mit Mehl bestäuben. Etwa zwei Drittel des Mürbteigs ausrollen. Aus dem restlichen Teig eine lange Rolle formen.",
            "Quarkmasse auf den Boden gießen. Kuchen etwa 55 Minuten backen. Gegen Ende der Backzeit den Eischnee vorbereiten.",
            "Dafür Eiweiße in einer sauberen Schüssel steif schlagen, Zucker dabei nach und nach einrieseln lassen. Eischnee auf dem Kuchen verteilen und Wellen formen. Kuchen inklusive der Baiserhaube noch einmal backen."
        )

        assertEquals(
            listOf(
                "270 g Weizenmehl",
                "70 g Zucker",
                "130 g Butter kalt",
                "1 Mittelgroßes Ei",
                "1 TL Backpulver"
            ),
            StepIngredientMatcher.zutatenFuerSchritt(0, zubereitung, zutaten)
        )
        assertEquals(
            listOf(
                "500 g Magerquark",
                "250 g Sahnequark",
                "3 Mittelgroße Eigelb",
                "140 g Zucker",
                "2 Päckchen Vanillepuddingpulver",
                "150 ml Sonnenblumenöl",
                "400 ml Milch"
            ),
            StepIngredientMatcher.zutatenFuerSchritt(1, zubereitung, zutaten)
        )
        assertEquals(
            emptyList<String>(),
            StepIngredientMatcher.zutatenFuerSchritt(2, zubereitung, zutaten)
        )
        assertEquals(
            listOf("3 Mittelgroße Eiweiß", "90 g Zucker"),
            StepIngredientMatcher.zutatenFuerSchritt(4, zubereitung, zutaten)
        )
    }

    @Test
    fun kaesekuchenErkenntRezeptteileAuchOhneEinzelneZutatennennung() {
        val zutaten = listOf(
            "270 g Weizenmehl",
            "70 g Zucker",
            "130 g Butter kalt",
            "1 Mittelgroßes Ei",
            "1 TL Backpulver",
            "500 g Magerquark",
            "250 g Sahnequark",
            "3 Mittelgroße Eigelb",
            "140 g Zucker",
            "2 Päckchen Vanillepuddingpulver",
            "150 ml Sonnenblumenöl",
            "400 ml Milch",
            "3 Mittelgroße Eiweiß",
            "90 g Zucker"
        )
        val zubereitung = listOf(
            "Alle Zutaten für den Boden zu einem Teig verkneten und kaltstellen.",
            "Für die Füllung alles glatt rühren.",
            "Boden in die Form drücken und die Füllung darauf verteilen.",
            "Für die Baiserhaube alles steif schlagen und auf dem Kuchen verteilen."
        )

        assertEquals(
            listOf(
                "270 g Weizenmehl",
                "70 g Zucker",
                "130 g Butter kalt",
                "1 Mittelgroßes Ei",
                "1 TL Backpulver"
            ),
            StepIngredientMatcher.zutatenFuerSchritt(0, zubereitung, zutaten)
        )
        assertEquals(
            listOf(
                "500 g Magerquark",
                "250 g Sahnequark",
                "3 Mittelgroße Eigelb",
                "140 g Zucker",
                "2 Päckchen Vanillepuddingpulver",
                "150 ml Sonnenblumenöl",
                "400 ml Milch"
            ),
            StepIngredientMatcher.zutatenFuerSchritt(1, zubereitung, zutaten)
        )
        assertEquals(
            emptyList<String>(),
            StepIngredientMatcher.zutatenFuerSchritt(2, zubereitung, zutaten)
        )
        assertEquals(
            listOf("3 Mittelgroße Eiweiß", "90 g Zucker"),
            StepIngredientMatcher.zutatenFuerSchritt(3, zubereitung, zutaten)
        )
    }
}
