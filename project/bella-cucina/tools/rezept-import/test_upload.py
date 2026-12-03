"""Validierung mit synthetischen Daten; keine Firebase-Verbindung."""

import json
from pathlib import Path
import tempfile
import unittest

from upload import RezeptFehler, lade_rezept


class ImportValidationTests(unittest.TestCase):
    def validate(self, **changes):
        recipe = {"name": "Testbrot", "kategorien": ["gebäck"], "zubereitung": ["Backen."],
                  "zutaten": ["100 g Mehl"], **changes}
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "rezept.json"
            path.write_text(json.dumps(recipe, ensure_ascii=False), encoding="utf-8")
            return lade_rezept(path)

    def test_valid_recipe_keeps_umlauts_and_default_portions(self):
        result = self.validate()
        self.assertEqual(result["kategorien"], ["gebäck"])
        self.assertEqual(result["portionen"], 1)

    def test_non_text_categories_are_reported_as_validation_error(self):
        with self.assertRaises(RezeptFehler):
            self.validate(kategorien=[42])

    def test_invalid_portions_never_reach_firestore(self):
        for value in [0, -1, "zwei", 1.5, True, None]:
            with self.subTest(value=value), self.assertRaises(RezeptFehler):
                self.validate(portionen=value)

    def test_step_ingredients_must_be_a_list_of_texts(self):
        for value in ["Mehl", 42, [42]]:
            with self.subTest(value=value), self.assertRaises(RezeptFehler):
                self.validate(zubereitungZutaten=[{"zutaten": value}])

    def test_missing_or_unreadable_input_is_a_validation_error(self):
        with self.assertRaises(RezeptFehler):
            lade_rezept(Path("nicht-vorhandenes-testrezept.json"))


if __name__ == "__main__":
    unittest.main()
