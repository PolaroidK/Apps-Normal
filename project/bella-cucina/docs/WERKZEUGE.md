# Werkzeuge

`project/bella-cucina/tools/` enthält PC-seitige Werkzeuge für Bella Cucina. Es ist **kein**
Gradle-Modul: die Android-App baut und läuft ohne dieses Verzeichnis, und
`settings.gradle.kts` verweist nicht darauf. Die Begründung, warum das Werkzeug
im Repository liegt, steht in
[ARCHITEKTUR](ARCHITEKTUR.md#entscheidungen). Signierung und
Release-Ablage übernehmen die gemeinsamen Werkzeuge in
`project/tools/android-release/` ([Signieranleitung](../../docs/SIGNIERUNG.md)).

## rezept-import

Lädt **bereits vorbereitete** Rezeptdateien nach Firestore – gedacht für den
Massenimport eines Altbestands, für die Wiederherstellung nach einem Fehler und
zum Prüfen von Rezeptdateien ohne laufenden Client.

Für einzelne neue Rezepte ist dieses Skript **nicht** der vorgesehene Weg: App und
WebApp lesen eine Vorlage per Import-Endpunkt ein und schreiben nach der Prüfung
selbst (siehe [ARCHITEKTUR](ARCHITEKTUR.md#entscheidungen)).
Das Skript enthält bewusst keine Rezepterkennung und ruft keinen
kostenpflichtigen Dienst auf.

### Einmalige Einrichtung

1. Python 3.11 oder neuer installieren.
2. Abhängigkeiten installieren:

   ```powershell
   cd project\bella-cucina\tools\rezept-import
   python -m venv .venv
   .\.venv\Scripts\Activate.ps1
   pip install -r requirements.txt
   ```

3. In der Firebase Console unter *Projekteinstellungen → Dienstkonten* einen
   privaten Schlüssel erzeugen und **außerhalb des Repositorys** ablegen:

   ```text
   %USERPROFILE%\.bella-cucina\serviceAccountKey.json
   ```

   Der Schlüssel darf niemals eingecheckt werden. Ein anderer Ort lässt sich per
   `--schluessel` angeben.

4. Dem Dienstkonto nur die benötigten IAM-Schreibrechte auf `rezepte` gewähren.
   Das Admin SDK verwendet IAM und umgeht die Client-Sicherheitsregeln.

### Ablauf

Die folgenden Aufrufe erfolgen aus dem Repository-Stamm.

1. Rezeptdateien im Format aus [DATENFORMAT](DATENFORMAT.md) nach
   `project/bella-cucina/tools/rezept-import/eingang/` legen – eine Datei je Rezept. Ein Beispiel liegt
   als [beispiel-rezept.json](../tools/rezept-import/beispiel-rezept.json) daneben.
2. Die Dateien durchlesen. Das ist der eigentliche Prüfschritt: das Format ist
   maschinell prüfbar, die inhaltliche Richtigkeit nicht.
3. Prüfen und laden:

   ```powershell
   python project/bella-cucina/tools/rezept-import/upload.py --pruefen   # nur validieren, nichts schreiben
   python project/bella-cucina/tools/rezept-import/upload.py # laden
   ```

Erfolgreich geladene Dateien wandern nach `erledigt/`. Beide Ordner sind in
`project/bella-cucina/.gitignore` ignoriert – Rezeptdateien und Fotos gehören nicht ins Repository.

### Was geprüft wird

- `name`, `kategorien`, `zubereitung` sind vorhanden und nicht leer
- alle Kategorien stehen in der Filterliste `ErlaubteKategorien` aus
  [Constants.kt](../app/src/main/java/de/solvex/bellacucina/data/Constants.kt)
- Zutaten sind entweder flach (`zutaten`) oder gruppiert (`zutatenGruppiert`)
- `zubereitungZutaten` hat genau so viele Einträge wie `zubereitung` Schritte
- der interne Marker `[[GRUPPE]]` kommt nicht in Nutzertexten vor

Ist **eine** Datei fehlerhaft, wird **keine** geschrieben. Die App löscht beim Sync
lokale Rezepte, die in `rezepte` fehlen – ein halb importierter Bestand
verschwindet also auf den Geräten wieder.

### Was das Skript bewusst nicht tut

- Es korrigiert keine Inhalte. Es prüft die Form, nicht die Richtigkeit.
- Es lädt keine Bilder hoch. Fotos gehören in Firebase Storage, die Adresse dann
  als `imageUrl` in die Rezeptdatei. Ein `foto`-Blob im Dokument stößt an das
  Firestore-Limit von 1 MiB.
- Es aktualisiert keine bestehenden Rezepte. Jeder Lauf legt neue an.
