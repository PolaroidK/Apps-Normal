package de.solvex.bellacucina.data

/**
 * Kategorien, die die App als Filter anbietet – **kleingeschrieben**.
 *
 * **WICHTIGER HINWEIS:** Seit der Einführung dynamischer Kategorien schränkt diese Liste
 * die Auswahl in der App nicht mehr ein. Sie dient nur noch als Referenz für Tests
 * und zur Sicherstellung der Icon-Konsistenz. In der App wird ungefiltert gezeigt,
 * was der Bestand tatsächlich enthält.
 *
 * Verglichen wird mit `it.lowercase() in ErlaubteKategorien`; gespeichert und
 * angezeigt wird dagegen Title Case ("Gebäck"). Die Langformen ("gebäck / kuchen")
 * stammen aus dem Altbestand und bleiben nur stehen, damit alte Rezepte nicht aus
 * dem Filter fallen. Neue Rezepte verwenden die Kurzform.
 *
 * Wer hier etwas ergänzt, ergänzt es auch in `web/shared/rezept-schema.ts`,
 * `docs/DATENFORMAT.md`, `tools/rezept-import/upload.py` und – damit ein Symbol
 * erscheint – in `getCategoryIcon` in `ui/components/RecipeCardComponents.kt`.
 */
val ErlaubteKategorien = setOf(
    "airfryer", "aufläufe", "beilagen", "dessert", "dessert / süßspeisen", "fleisch",
    "frühstück", "gebäck", "gebäck / kuchen", "glutenfrei", "marinaden", "marmelade",
    "pasta", "salate", "sandwich", "sandwiches / toast", "saucen", "suppen",
    "suppen / eintöpfe", "thermomix", "mocktails", "cocktails"
)

/**
 * Kategorien in der Schreibweise, in der sie **gespeichert** werden.
 *
 * Kurzformen in Title Case – das ist die im Bestand gelebte Schreibweise. Wird beim
 * Rezeptimport zur Auswahl angeboten und der Erkennung als erlaubte Werte
 * übergeben, damit keine abweichende Schreibweise entsteht.
 *
 * Die Langformen aus [ErlaubteKategorien] stehen hier absichtlich **nicht**: sie
 * würden in der Kategorieübersicht als zweiter Eintrag neben der Kurzform
 * erscheinen. Gleiche Liste wie `STANDARD_KATEGORIEN` in
 * `web/shared/rezept-schema.ts`.
 */
val StandardKategorien = listOf(
    "Airfryer", "Aufläufe", "Beilagen", "Dessert", "Fleisch", "Frühstück", "Gebäck",
    "Glutenfrei", "Marinaden", "Marmelade", "Mocktails", "Pasta", "Salate",
    "Sandwich", "Saucen", "Suppen", "Thermomix"
)
