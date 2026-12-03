"""Lädt geprüfte Rezept-JSON-Dateien nach Firestore.

Das Werkzeug schreibt in die Collection `rezepte`. Es ist die einzige Stelle, die
das für vorbereitete Stapelimporte tut; App und WebApp schreiben einzelne Rezepte
nach menschlicher Prüfung über ihre eigenen Repository-Schnittstellen. Das Dateiformat ist in
project/bella-cucina/docs/DATENFORMAT.md beschrieben.

Aufruf (Windows):
    python upload.py --pruefen
    python upload.py
"""

from __future__ import annotations

import argparse
import json
import shutil
import sys
from pathlib import Path

# firebase_admin wird erst in verbinde() importiert, damit --pruefen ohne
# installierte Abhängigkeiten läuft.

# Filterliste in Kleinschreibung, identisch zu ErlaubteKategorien in
# project/bella-cucina/app/src/main/java/de/solvex/bellacucina/data/Constants.kt.
#
# Wichtig: Die App vergleicht mit `it.lowercase() in ErlaubteKategorien`,
# gespeichert wird aber Title Case ("Gebäck / Kuchen"). Der Vergleich hier muss
# genauso kleinschreiben, sonst lehnt das Werkzeug gültige Rezepte ab.
ERLAUBTE_KATEGORIEN = {
    "airfryer", "aufläufe", "beilagen", "dessert", "dessert / süßspeisen",
    "fleisch", "frühstück", "gebäck", "gebäck / kuchen", "glutenfrei", "marinaden",
    "marmelade", "pasta", "salate", "sandwich", "sandwiches / toast",
    "saucen", "suppen", "suppen / eintöpfe", "thermomix", "mocktails",
    "cocktails",
}

GRUPPEN_MARKER = "[[GRUPPE]] "

BASIS = Path(__file__).resolve().parent
EINGANG = BASIS / "eingang"
ERLEDIGT = BASIS / "erledigt"

# Die Windows-Konsole verwendet standardmäßig keine UTF-8-Ausgabe; ohne das
# hier erscheinen Umlaute in Meldungen und Rezeptnamen zerlegt.
if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")


class RezeptFehler(Exception):
    """Ein Rezept ist nicht importierbar."""


def lade_rezept(pfad: Path) -> dict:
    """Liest eine Rezeptdatei und prüft sie gegen das Datenformat."""
    try:
        rohdaten = json.loads(pfad.read_text(encoding="utf-8"))
    except (json.JSONDecodeError, UnicodeError, OSError) as fehler:
        raise RezeptFehler(f"Kein gültiges JSON: {fehler}") from fehler

    if not isinstance(rohdaten, dict):
        raise RezeptFehler("Die Datei muss ein einzelnes JSON-Objekt enthalten.")

    name = rohdaten.get("name")
    if not isinstance(name, str) or not name.strip():
        raise RezeptFehler("Das Feld 'name' fehlt oder ist leer.")

    zubereitung = rohdaten.get("zubereitung")
    if not isinstance(zubereitung, list) or not zubereitung:
        raise RezeptFehler("Das Feld 'zubereitung' fehlt oder ist leer.")
    if any(not isinstance(schritt, str) for schritt in zubereitung):
        raise RezeptFehler("'zubereitung' darf nur Texte enthalten.")

    kategorien = rohdaten.get("kategorien")
    if not isinstance(kategorien, list) or not kategorien:
        raise RezeptFehler("Das Feld 'kategorien' fehlt oder ist leer.")
    if any(not isinstance(kategorie, str) for kategorie in kategorien):
        raise RezeptFehler("'kategorien' darf nur Texte enthalten.")
    unbekannt = [k for k in kategorien if k.lower() not in ERLAUBTE_KATEGORIEN]
    if unbekannt:
        raise RezeptFehler(
            "Unbekannte Kategorien: "
            + ", ".join(repr(k) for k in unbekannt)
            + ". Erlaubt sind ausschließlich die Werte aus Constants.kt."
        )

    portionen = rohdaten.get("portionen", 1)
    if isinstance(portionen, bool) or not isinstance(portionen, int) or portionen < 1:
        raise RezeptFehler("'portionen' muss eine positive ganze Zahl sein.")

    rezept: dict = {
        "name": name.strip(),
        "kategorien": kategorien,
        "zubereitung": zubereitung,
        "portionen": portionen,
        "zeit": str(rohdaten.get("zeit") or ""),
        "schwierigkeit": str(rohdaten.get("schwierigkeit") or ""),
        "tipps": str(rohdaten.get("tipps") or ""),
    }

    rezept.update(_zutaten_pruefen(rohdaten))
    rezept["zubereitungZutaten"] = _schritt_zutaten_pruefen(rohdaten, len(zubereitung))

    # Der Bestand führt beide Zutatenfelder: die Gruppen und dieselben Zutaten
    # flach. Die App liest bevorzugt die Gruppen, aber ein Rezept ohne "zutaten"
    # wäre das einzige im Bestand ohne dieses Feld.
    if "zutatenGruppiert" in rezept and "zutaten" not in rezept:
        rezept["zutaten"] = [
            zutat for gruppe in rezept["zutatenGruppiert"] for zutat in gruppe.get("zutaten", [])
        ]

    bild = rohdaten.get("imageUrl")
    if isinstance(bild, str) and bild.strip():
        rezept["imageUrl"] = bild.strip()

    return rezept


def _zutaten_pruefen(rohdaten: dict) -> dict:
    """Prüft 'zutatenGruppiert' bzw. 'zutaten'. Gruppiert hat Vorrang."""
    gruppiert = rohdaten.get("zutatenGruppiert")
    if isinstance(gruppiert, list) and gruppiert:
        for gruppe in gruppiert:
            if not isinstance(gruppe, dict):
                raise RezeptFehler("Jeder Eintrag in 'zutatenGruppiert' muss ein Objekt sein.")
            zutaten = gruppe.get("zutaten")
            if not isinstance(zutaten, list) or any(not isinstance(z, str) for z in zutaten):
                raise RezeptFehler("'zutatenGruppiert[].zutaten' muss eine Liste von Texten sein.")
            if any(z.startswith(GRUPPEN_MARKER) for z in zutaten):
                raise RezeptFehler(
                    f"'{GRUPPEN_MARKER}' ist ein interner Marker und darf nicht in Zutaten stehen."
                )
        return {"zutatenGruppiert": gruppiert}

    zutaten = rohdaten.get("zutaten")
    if not isinstance(zutaten, list) or not zutaten:
        raise RezeptFehler("Es fehlen Zutaten: entweder 'zutaten' oder 'zutatenGruppiert' angeben.")
    if any(not isinstance(z, str) for z in zutaten):
        raise RezeptFehler("'zutaten' darf nur Texte enthalten.")
    if any(z.startswith(GRUPPEN_MARKER) for z in zutaten):
        raise RezeptFehler(
            f"'{GRUPPEN_MARKER}' ist ein interner Marker und darf nicht in Zutaten stehen. "
            "Für Gruppen 'zutatenGruppiert' verwenden."
        )
    return {"zutaten": zutaten}


def _schritt_zutaten_pruefen(rohdaten: dict, anzahl_schritte: int) -> list[dict]:
    """Prüft die Schritt-Zutaten-Zuordnung und bringt sie in die Form des Bestands.

    Gelesen werden beide Schreibweisen; geschrieben wird die Objektform
    ``[{"zutaten": [...]}, ...]``, die der Bestand durchgängig verwendet.
    """
    zuordnung = rohdaten.get("zubereitungZutaten")
    if zuordnung is None:
        return [{"zutaten": []} for _ in range(anzahl_schritte)]
    if not isinstance(zuordnung, list):
        raise RezeptFehler("'zubereitungZutaten' muss eine Liste sein.")

    ergebnis: list[dict] = []
    for eintrag in zuordnung:
        if isinstance(eintrag, list):
            werte = eintrag
        elif isinstance(eintrag, dict):
            werte = eintrag.get("zutaten") or []
        else:
            raise RezeptFehler(
                "Jeder Eintrag in 'zubereitungZutaten' muss eine Liste oder ein Objekt "
                "mit 'zutaten' sein."
            )
        if not isinstance(werte, list) or any(not isinstance(z, str) for z in werte):
            raise RezeptFehler("'zubereitungZutaten' darf nur Texte enthalten.")
        ergebnis.append({"zutaten": list(werte)})

    if len(ergebnis) != anzahl_schritte:
        raise RezeptFehler(
            f"'zubereitungZutaten' hat {len(ergebnis)} Einträge, "
            f"'zubereitung' aber {anzahl_schritte} Schritte. Die Reihenfolge muss "
            "genau übereinstimmen, sonst hebt der Kochmodus die falschen Zutaten hervor."
        )
    return ergebnis


def verbinde(schluessel: Path):
    """Baut die Firestore-Verbindung auf. Importiert firebase_admin erst hier."""
    if not schluessel.exists():
        raise SystemExit(
            f"Dienstkonto-Schlüssel nicht gefunden: {schluessel}\n"
            "Der Schlüssel gehört nicht ins Repository. Pfad mit --schluessel angeben."
        )
    try:
        import firebase_admin
        from firebase_admin import credentials, firestore
    except ImportError as fehler:
        raise SystemExit(
            "firebase-admin ist nicht installiert.\n"
            "    pip install -r requirements.txt"
        ) from fehler

    firebase_admin.initialize_app(credentials.Certificate(str(schluessel)))
    return firestore.client()


def schreibe_rezept(db, rezept: dict) -> int:
    """Vergibt die nächste freie ID und schreibt das Rezept in einer Transaktion."""
    from firebase_admin import firestore

    collection = db.collection("rezepte")

    @firestore.transactional
    def _schreiben(transaction) -> int:
        vorhandene = collection.order_by("id", direction=firestore.Query.DESCENDING).limit(1)
        treffer = list(vorhandene.stream(transaction=transaction))
        naechste_id = (treffer[0].get("id") + 1) if treffer else 1
        transaction.set(collection.document(str(naechste_id)), {**rezept, "id": naechste_id})
        return naechste_id

    return _schreiben(db.transaction())


def main() -> int:
    parser = argparse.ArgumentParser(description="Rezepte nach Firestore laden.")
    parser.add_argument(
        "--schluessel",
        type=Path,
        default=Path.home() / ".bella-cucina" / "serviceAccountKey.json",
        help="Pfad zum Firebase-Dienstkonto-Schlüssel (außerhalb des Repositorys).",
    )
    parser.add_argument(
        "--pruefen",
        action="store_true",
        help="Dateien nur prüfen, nichts nach Firestore schreiben.",
    )
    argumente = parser.parse_args()

    EINGANG.mkdir(exist_ok=True)
    dateien = sorted(EINGANG.glob("*.json"))
    if not dateien:
        print(f"Keine Rezeptdateien in {EINGANG}")
        return 0

    geprueft: list[tuple[Path, dict]] = []
    fehlerhaft = 0
    for pfad in dateien:
        try:
            geprueft.append((pfad, lade_rezept(pfad)))
            print(f"[ok]     {pfad.name}")
        except RezeptFehler as fehler:
            print(f"[FEHLER] {pfad.name}: {fehler}")
            fehlerhaft += 1

    if argumente.pruefen:
        print(f"\nGeprüft: {len(dateien)} Dateien, {fehlerhaft} mit Fehlern. Nichts geschrieben.")
        return 1 if fehlerhaft else 0

    if fehlerhaft:
        print(
            f"\nAbbruch: {fehlerhaft} Datei(en) sind fehlerhaft. Es wurde nichts geschrieben.\n"
            "Ein halb importierter Bestand verschwindet auf den Geräten wieder – "
            "erst korrigieren, dann erneut starten."
        )
        return 1

    db = verbinde(argumente.schluessel)
    ERLEDIGT.mkdir(exist_ok=True)
    for pfad, rezept in geprueft:
        rezept_id = schreibe_rezept(db, rezept)
        shutil.move(str(pfad), str(ERLEDIGT / pfad.name))
        print(f"[geladen] {rezept['name']} → id {rezept_id}")

    print(f"\n{len(geprueft)} Rezept(e) geladen. Dateien liegen jetzt in {ERLEDIGT}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
