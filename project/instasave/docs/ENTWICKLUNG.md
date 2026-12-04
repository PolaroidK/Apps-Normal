# Entwicklung und Prüfen

## Voraussetzungen

- JDK 21
- Android SDK mit Plattform 36 und Build Tools 36.0.0
- Python 3.11 oder neuer für die Store-Aufnahmen
- Node.js 24 für die Parser-Fixtures

## Einrichtung

Android Studio öffnet den Ordner `project/instasave/`. `ANDROID_HOME` muss auf das
SDK zeigen; alternativ erzeugt Android Studio eine ignorierte
`project/instasave/local.properties`. Der Gradle Wrapper 9.9.1 und das Android
Gradle Plugin 9.5.1 sind festgelegt. Alle Befehle unten laufen aus der
Repository-Wurzel. Die Python-Pakete für Bild- und Aufnahmeprüfungen:

```powershell
python -m pip install -r project/instasave/tools/requirements.txt
```

## Aufbau

Die App liegt in `app/`, die Parser-Tests mit synthetischen Fixtures in `tests/funktionen/parser/`,
die Kopfgrafik des Überblicks in `assets/branding/`, das Aufnahmewerkzeug der Store-Bilder in `tools/` und
Fachanleitungen in `docs/`. Die App verwendet Android-Plattformkomponenten ohne
zusätzliche Laufzeitbibliotheken; Tests verwenden JUnit 4.13.2.

### Komponenten und Fachgrenzen

- `de/solvex/instasave/MainActivity`: Navigation, eingehende Teilen-Intents und Ablauf.
- `de/solvex/instasave/ui`: Darstellung, Mediengalerie, Einzelansicht und Player.
- `de/solvex/instasave/parse`: URL-Prüfung, HTTP-Begrenzung und Parser-Koordination.
- `de/solvex/instasave/download`: DownloadManager-Aufträge, Dateizugriff und MIME-Typen.
- `app/src/main/assets/parsers`: syntaktisch getrennte öffentliche Plattformparser.

Die App speichert keine Instagram-/Facebook-Anmeldedaten dauerhaft. Wiedergabe und Decoder werden beim Verlassen freigegeben. Vorschau-Erzeugung läuft außerhalb des UI-Threads mit begrenztem Bildcache.

## Bauen

```powershell
.\project\instasave\gradlew.bat -p project\instasave assembleDebug
```

Unter Linux und macOS entsprechend `bash project/instasave/gradlew -p project/instasave …`.
Die Debug-APK entsteht unter `build/instasave/app/outputs/apk/debug/`. Debug-Builds
benötigen keine privaten Schlüssel und tragen eine andere Signatur als die
offizielle Fassung.

## Prüfen

```powershell
.\project\instasave\gradlew.bat -p project\instasave testDebugUnitTest lintDebug assembleDebug
npm run test:changed --prefix project/instasave
```

`testDebugUnitTest` enthält den gemeinsamen Android-Grundtest aus
`project/tools/android-grundtest/`, eingebunden über
`project/gradle/android-grundtest.gradle`; die Kernaktion von InstaSave ist
`LinkDownloadKernaktion`.

Die Funktionstests der App liegen in `de.solvex.instasave.funktionen.<einheit>`,
die der Parser-Skripte (`app/src/main/assets/parsers/`) als Einheit `parser` in
`tests/funktionen/parser/`. Einheiten und Pfade stehen in [`testplan.json`](../testplan.json), der Aufruf in der
[gemeinsamen Entwicklung](../../docs/ENTWICKLUNG.md#teststufen-und-gemeinsame-bausteine).

### Abnahme

Vor jedem Release am signierten Release-Build abhaken, auf `Galaxy_S25_Ultra`. Das Ergebnis steht im Abschlussbericht, nicht im Repository.

- [ ] Frisch installieren: Der Erststart zeigt die Startansicht, die App-Info nennt die Version.
- [ ] Über die vorige signierte Version aktualisieren: Einstellungen und gespeicherte Medien bleiben erhalten.
- [ ] Einen öffentlichen Testlink teilen und herunterladen: Die Datei erscheint in der Galerie.
- [ ] Ohne Netz: Der Download meldet sich verständlich statt abzustürzen.
- [ ] Deinstallieren: Die App verschwindet, bereits gespeicherte Medien bleiben in der Galerie.

## Vorschau

Die echten, isolierten Emulatoraufnahmen liegen in `docs/screenshots/store/`, ihr Aufnahmeprotokoll in `contracts/store-screenshots.json`. Aufnahme, künstliche Medien und Paketprüfung stehen in [VORSCHAU](VORSCHAU.md).

## Version und Release

Die führende Produktversion steht in `gradle.properties` als `release.versionName`. Aktuell: `1.0` / Build `1`.

```powershell
python project/tools/android-release/build_signed_release.py --area instasave
```

Der Release-Build verwendet die gemeinsame Solvex-Signiersicherung, R8 und
Ressourcenoptimierung und bettet Store-Icon, Beschreibung, aktuellen Changelog
und die vier Aufnahmen in die APK ein. Voraussetzungen stehen in der
[Signieranleitung](../../docs/SIGNIERUNG.md).

## CI

`instasave-check.yml` prüft bei jeder Änderung des Bereichs Parser-Fixtures,
JVM-Tests, Lint sowie Debug- und Release-Build. `instasave-release.yml` ruft diesen Prüfweg auf und
baut, signiert und veröffentlicht einen Release nur bei manuellem Start auf dem
Bereichstag `instasave/v<Version>`.
