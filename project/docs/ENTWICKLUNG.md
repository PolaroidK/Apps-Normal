# Gemeinsame Entwicklung

Diese Anleitung beschreibt, was alle Bereiche gemeinsam nutzen: Werkzeuge,
Stammprüfung, Teststufen, Workflows, Secrets und den Release-Ablauf. Bauen und
Prüfen der einzelnen Produkte stehen in `project/<bereich>/docs/ENTWICKLUNG.md`.

## Voraussetzungen

- Python 3.11 oder neuer für Stammprüfung und Release-Werkzeuge
- JDK 21 und Android SDK für die Android-Bereiche
- PowerShell 7 für die Windows-Werkzeuge (`windows-release`, `dotnet-tests`)
- GnuPG für die verschlüsselte Signiersicherung

Weitere Werkzeuge wie Node.js nennt die Anleitung des jeweiligen Bereichs.

### Emulatoren

Gerätetests, Prüfläufe und Store-Aufnahmen aller Bereiche nutzen verbindlich
diese zwei AVDs. Weitere AVDs werden nicht angelegt.

| AVD | Vorbild | Image | Anzeige | Port |
| --- | --- | --- | --- | --- |
| `Galaxy_S25_Ultra` | Galaxy S25 Ultra | `system-images;android-37.0;google_apis_playstore_ps16k;x86_64` | 1440 × 3120, 560 dpi | 5582 |
| `Galaxy_Watch` | Galaxy Watch, rund | `system-images;android-36.1;android-wear-signed;x86_64` | 480 × 480, 320 dpi | 5584 |

Beide stehen auf Deutsch, Zeitzone Europe/Berlin, Schriftgröße 1,0 und ohne
Bedienungshilfen; sie enthalten keine persönlichen Konten. Die Uhr übernimmt die
Systemsprache erst von einem gekoppelten Handy; ungekoppelt bleibt ihre
Systemoberfläche englisch, die Apps selbst zeigen ihre deutschen Texte.

Anlegen aus der Repository-Wurzel, danach in `config.ini` des AVD die
Anzeigewerte aus der Tabelle eintragen (bei der Uhr zusätzlich
`hw.lcd.circular=true`):

```powershell
'no' | & "$env:ANDROID_HOME/cmdline-tools/latest/bin/avdmanager.bat" create avd -n Galaxy_S25_Ultra -k 'system-images;android-37.0;google_apis_playstore_ps16k;x86_64' -d pixel_9_pro_xl
'no' | & "$env:ANDROID_HOME/cmdline-tools/latest/bin/avdmanager.bat" create avd -n Galaxy_Watch -k 'system-images;android-36.1;android-wear-signed;x86_64' -d wearos_large_round
```

Beim ersten Start die Systemsprache in den Einstellungen auf Deutsch
(Deutschland) stellen; die Zeitzone setzt
`adb -s emulator-<Port> shell cmd alarm set-timezone Europe/Berlin` nach
`cmd time_zone_detector set_auto_detection_enabled false`. Gestartet wird immer
mit festem Port, etwa
`emulator -avd Galaxy_S25_Ultra -port 5582`, und angesprochen ausschließlich über
`emulator-5582` beziehungsweise `emulator-5584`, nie über die Reihenfolge
angeschlossener Geräte. Persönliche Geräte sind nie Ziel einer Prüfung.

## Einrichtung

Jeder Bereich unter `project/<bereich>/` ist eine eigene Gradle-Build-Wurzel mit
Wrapper. Gemeinsame Gradle-Eingaben liegen in `project/gradle/`:
`android.versions.toml` mit den gemeinsamen Plattformwerten (als Version
Catalog `androidCommon`), `android-grundtest.gradle`, `android-release.gradle`
und `android-store-inhalte.gradle`. Ausgaben aller Bereiche landen unter
`build/<bereich>/`. Lokale Konfiguration, Zugangsdaten und Sicherungen liegen
ignoriert unter `.local/`, die verschlüsselte Signiersicherung unter
`.local/signing/`.

### Store-Inhalte

Jedes App-Modul bindet `project/gradle/android-store-inhalte.gradle` ein. Der
Baustein legt beim Build die Inhalte des Solvex-Store-Eintrags in die APK; das
Solvex-Dashboard übernimmt sie beim Hochladen.

| Asset | Quelle | Handy-App | Uhr-App |
| --- | --- | --- | --- |
| `assets/changelog.txt` | Aufzählungspunkte des obersten Versionsabschnitts der `CHANGELOG.md` | ja | nein |
| `assets/store-description.txt` | Abschnitt `## Beschreibung` der `UEBERBLICK.md` | ja | nein |
| `assets/store-icon.png` | `store-icon.png` im Modul | ja | wenn vorhanden |
| `assets/store-screenshots/` | `docs/screenshots/store/` beziehungsweise `docs/screenshots/store/wear/` | wenn vorhanden | wenn vorhanden |

Ein Abschnitt `## Noch nicht veröffentlicht` zuoberst gehört noch zu keiner
Version und wird übersprungen. Die Überschrift des darauf folgenden obersten
Versionsabschnitts muss `## Version <versionName> – <Datum>` lauten, sonst
bricht der Build ab; fehlen `CHANGELOG.md` oder die Beschreibung, ebenso.
Store-Bilder liegen nur in `docs/screenshots/store/` (Uhr:
`docs/screenshots/store/wear/`); andere Bilder unter `docs/screenshots/`
gelangen nicht in die APK. Höchstens acht Bilder in
Dateinamenreihenfolge wandern als `01-<name>.<endung>`, `02-…` in die APK;
Umlaute werden umgeschrieben, eine Nummer im Quellnamen entfällt. Liegt das Icon
nicht als `store-icon.png` im Modul, setzt das Modul vor der Einbindung
`extra["storeIcon"] = "<Pfad>"`.

## Stammprüfung

```powershell
python -B project/tools/check_repository.py
python -m unittest discover -s project/tools -p test_check_repository.py
```

Die gemeinsame Stammprüfung (Baustein `stammpruefung`) prüft Regeldatei,
Standardversion und Abschnittsaufbau, den Dateikatalog, Pflichtdokumente,
Dokumentnamen und Abschnittsfolgen, Release-Notes, Tags, Markdown-Links, den
Workflowkatalog samt Pfadfiltern und Action-Pins, die Einbindung der
Android-Bausteine und die Stände aller Bausteine in `project/tools/bausteine.json`.
Eine benannte Abweichung nimmt genau den Befund aus, dessen Schlüsselpfad sie
nennt und dessen Pfad sie aufführt. Repositoryeigene Zusatzprüfungen stehen in
`project/tools/check_repository_local.py` (hier: `minSdk 35` in
`project/gradle/android.versions.toml`). `repository-check.yml` führt sie bei
jedem Push und Pull Request aus; mit `--root <Pfad>` prüft sie ein anderes
Repository.

## Teststufen und gemeinsame Bausteine

| Stufe | Inhalt | Lauf |
| --- | --- | --- |
| 1 – Grundlagen | Stammprüfung, gemeinsame Werkzeuge | jeder Prüflauf |
| 2 – Grundtest | Android-Grundtest je App-Modul | jeder Prüflauf (`testDebugUnitTest`) |
| 3 – Funktionstests | eigene Regeln eines Bereichs im Paket `<hauptpaket>.funktionen.<einheit>` | bei Änderung der Einheit laut `testplan.json` |
| 4 – Abnahme | Gerätetests (`run_device_tests.py`), signierter Build mit Signatur- und Paketprüfung | Release-Weg |

Funktionstests laufen ohne `-Pfunktionen` nicht mit. Lokal und im Prüfweg führt
sie dieser Aufruf aus dem Bereichsordner aus; die Einheiten und ihre Pfade stehen
in `project/<bereich>/testplan.json`:

```powershell
.\gradlew.bat -Pfunktionen testDebugUnitTest --tests '*.funktionen.<einheit>.*'
.\gradlew.bat -Pfunktionen testDebugUnitTest --tests '*.funktionen.*'
```

Der Prüfweg wählt die Einheiten mit `select_tests.py` aus den geänderten Pfaden,
bei manuellem Start und im Release-Weg alle.

npm-Pakete legen ihre Tests mit node:test in Stufenordner unter `tests/`
(`grundlagen/`, `grundtest/`, `funktionen/<einheit>/`, `abnahme/`, Helfer in
`hilfen/`) und führen sie über den gemeinsamen Testrunner aus. Ein Bereich darf
mehrere Pakete haben; jedes führt dieselben Skripte mit seinem relativen Pfad
zum Runner:

```json
"test": "node ../../tools/test-runner.mjs <bereich>",
"test:changed": "node ../../tools/test-runner.mjs <bereich> --stufe funktionen --geaendert"
```

Firebase-Pakete betten denselben Aufruf in
`firebase emulators:exec … "<aufruf>"` ein. `test:changed` vergleicht mit dem
Stand aus der Umgebungsvariable `TEST_BASIS`, ohne sie mit `origin/main`; ein
nicht auflösbarer Stand (etwa 40 Nullen) wählt alle Funktionstests. Ein Paket
ohne eigene Stufe 1 und 2 besteht `npm test` ohne Tests, wenn der Grundtest des
Produkts an anderer Stelle liegt.

Gemeinsame Bausteine:

- `project/tools/android-grundtest/`: Android-Grundtest. Jedes App-Modul
  liefert nur seine Kernaktion als Umsetzung von
  `de.solvex.androidtest.Kernaktion`.
- `project/tools/android-release/` mit `project/gradle/android-release.gradle`:
  Versionsschema, Signierung, Sicherungsprüfung und Paketprüfung der
  Release-APKs; jeder Bereich liefert nur `project/<bereich>/signing/release.json`. Details in der
  [Signieranleitung](SIGNIERUNG.md).
- `project/gradle/android-store-inhalte.gradle`: Store-Inhalte im Paket, siehe
  [Store-Inhalte](#store-inhalte).
- `project/tools/cleanup-artifacts.cjs`: entfernt kurzlebige Actions-Artefakte
  der Release-Läufe.
- `project/tools/test-runner.mjs` mit `project/tools/testing/`: Testrunner und
  Testhelfer der npm-Pakete (Stufen als Ordner unter `tests/`, Auswahl der
  Funktionstests über `testplan.json` und `select_tests.py`). Ein Bereich darf
  mehrere npm-Pakete haben; das Paket ist das Arbeitsverzeichnis von `npm run`.
- `project/tools/dotnet-tests/Test-Stufen.ps1`: Teststufen der .NET-Produkte
  (`-Bereich <bereich> -Stufe <1-4>`). Testprojekte sind `tests/*/*.csproj`,
  Tests tragen das xUnit-Trait `Category` mit `Grundlagen`, `Grundtest`,
  `Funktion:<einheit>` oder `Abnahme`; Stufe 3 wählt wie bei npm über
  `testplan.json` gegen `TEST_BASIS`. `Test-DotnetStufen.ps1` prüft ihn an
  einem synthetischen xUnit-Projekt.
- `project/tools/windows-release/Test-WindowsInstaller.ps1`: Installer-Abnahme
  (Stufe 4) für Windows-Programme mit MSI aus genau einem WiX-Projekt
  `installer/*.wixproj` (`dotnet build -p:Version=<Version>`, unsigniert):
  Installation einer älteren Version, Update, Deinstallation. Installiert wird
  nur auf einem isolierten GitHub-Runner; `Test-WindowsInstallerProbe.ps1`
  prüft sie an einem synthetischen MSI-Produkt.
- `release_assets.py` (Baustein release-abgleich): gleicht nach dem Veröffentlichen die Assets
  des GitHub-Release mit der gebauten Auslieferung ab. Es lädt jedes Asset über die GitHub-API
  (Token aus `GITHUB_TOKEN`) erneut herunter und vergleicht Größe, SHA-256 und den von GitHub
  gemeldeten Digest mit der lokalen Datei; fehlende, zusätzliche oder abweichende Assets lassen
  den Lauf fehlschlagen. Aufruf
  `python -B project/tools/release_assets.py --repo <besitzer/name> --tag <tag> <dateien…>`;
  er ist für alle Auslieferungsarten mit Datei-Assets gedacht (hier APKs, in den
  Windows-Repositories MSI). Der Test läuft ohne Netz gegen eine nachgebildete API.
- `release_state.py` (Release-Stand, Versionsstelle je Technik), `run_device_tests.py` mit
  `repository-device-check.yml` (Gerätetests), `select_tests.py` (Testauswahl)
  und `kopfbild/` (Kopfbild aus `project/assets/header.svg`:
  `npm ci --prefix project/tools/kopfbild`, dann `node project/tools/kopfbild/render-header.mjs`).

Apps-Normal ist das führende Repository aller gemeinsamen Bausteine. Es enthält
alles, was die anderen Repositories (Apps-DB, Knuddels mit seinen UserApps,
Windows-Programme) brauchen; diese halten bytegleiche Kopien.
`project/tools/bausteine.json` führt je Baustein das führende Repository und
jede Datei mit dem SHA-256 ihres Stands (Textdateien mit LF). Die Stammprüfung
schlägt fehl, sobald eine Datei davon abweicht. Wer einen Baustein ändert, trägt
den neuen Stand dort im selben Commit nach und überträgt ihn auf Auftrag in die
nutzenden Repositories.

## Workflows

| Bereich | Prüfung | Release | Bereichstag |
| --- | --- | --- | --- |
| Bella Cucina | `bella-cucina-check.yml` | `bella-cucina-release.yml` | `bella-cucina/v<Version>` |
| InstaSave | `instasave-check.yml` | `instasave-release.yml` | `instasave/v<Version>` |
| Solvex | `solvex-check.yml` | `solvex-release.yml` | `solvex/v<Version>` |
| PlanSync | `plansync-check.yml`, `plansync-check-web.yml`, `plansync-check-firebase.yml` | `plansync-release.yml` | `plansync/v<Version>` |
| Kontaktkur | `kontaktkur-check.yml` | `kontaktkur-release.yml` | `kontaktkur/v<Version>` |

Die Prüfwege laufen bei jedem Push auf einen Branch und bei Pull Requests mit
den Pfaden ihres Bereichs, außerdem manuell und per `workflow_call`. Gleichartige
Jobs übernehmen die gemeinsamen Prüfabläufe `repository-android-check.yml`
(Eingabe `tasks` für Uhr- und Kernmodule), `repository-web-check.yml`
(`directory`, `prepare`, `audit`; führt `npm test` und `npm run test:build`
aus, soweit vorhanden) und `repository-firebase-check.yml` (Baustein
pruef-workflows).

Für das ganze Repository:

- `repository-check.yml`: Stammprüfung und Tests der gemeinsamen Werkzeuge
  einschließlich der Release-Werkzeuge, bei jedem Push und Pull Request.
- `repository-artifact-cleanup.yml`: räumt nach jedem Release-Lauf dessen
  Artefakte auf.

Prüfwege verwenden `contents: read` und keine Signier-Secrets. Die
Firebase-Prüfungen laufen gegen lokale Emulatoren mit synthetischen Daten.

## Secrets

Nur Namen; Werte liegen ausschließlich in geschützten Repository-Secrets.
Base64 ist keine Verschlüsselung.

- `ANDROID_SIGNING_BACKUP_BASE64`: verschlüsselte Signiersicherung; aus ihr
  signieren die Release-Wege über `build_signed_release.py`.
- `ANDROID_SIGNING_BACKUP_PASSWORD`: Archivpasswort der Sicherung.

## Release

Ein Tag-Push veröffentlicht nichts. Der Release-Weg `<bereich>-release.yml`
wird manuell auf dem bestehenden Bereichstag gestartet („Use workflow from“:
Tag `<bereich>/v<Version>`, Eingabe `tag` mit demselben Wert). Er

1. prüft zuerst mit `release_state.py --release` (Baustein release-stand), dass Tag, Versionsstelle
   und die erste Zeile von `docs/RELEASE_NOTES.md` („<Produktname> <Version>“)
   zusammenpassen,
2. führt danach parallel den Prüfweg des Bereichs per `workflow_call` vollständig aus, bei
   PlanSync zusätzlich die Gerätetests der Stufe 4 über
   `repository-device-check.yml`. Mehrere Prüfwege eines Bereichs (PlanSync: Android, Web,
   Firebase) laufen ebenfalls parallel; ihre concurrency-Gruppen enthalten den Dateinamen und
   bleiben deshalb auch per `workflow_call` eindeutig,
3. baut und signiert, ebenfalls parallel, mit `build_signed_release.py` aus der Signiersicherung,
   prüft Zertifikat, Paketdaten und Store-Inhalte und legt die APKs unter
   `build/<bereich>/delivery/` ab.

Die Jobs warten nicht aufeinander; die Dauer entspricht dem längsten Job. Ohne
`publish=true` endet er dort als Abnahmelauf. Nur mit `publish=true` und erst,
wenn alle Jobs grün sind,
erstellt ein eigener Job mit `contents: write` den GitHub-Release mit dem Titel
„<Produktname> <Version>“, `docs/RELEASE_NOTES.md` als unverändertem Text und
den abgelegten APKs; vorhandene Releases werden nicht überschrieben. Danach lädt
derselbe Job die Assets mit `release_assets.py` (Baustein release-abgleich) erneut
von GitHub und vergleicht sie per SHA-256 und GitHub-Digest mit den gebauten APKs;
bei Abweichung, fehlenden oder zusätzlichen Assets schlägt der Lauf fehl. Ein
erfolgreicher Abgleich ist der Asset-Nachweis des Release.

Die Releases-Ablage füllt Brieftaube aus den veröffentlichten GitHub-Releases;
Werkzeuge und Workflows dieses Repositorys legen dort nichts ab. Voraussetzungen
des signierten Builds stehen in der [Signieranleitung](SIGNIERUNG.md).
