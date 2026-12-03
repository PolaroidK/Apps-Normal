# Entwicklung und Prüfen

## Voraussetzungen

- JDK 21 und Android SDK 37
- Python 3.11 oder neuer für Signierung und Emulatorprüfung
- Node.js 24 ab 24.12.0 für Web, Cloud Functions und Firebase-Prüfung
- Für die Emulatorprüfung: Android Emulator und die gemeinsamen AVDs
  `Galaxy_S25_Ultra` und `Galaxy_Watch` (siehe [gemeinsame Entwicklung](../../docs/ENTWICKLUNG.md#emulatoren))

## Einrichtung

Android Studio öffnet `project/plansync/`. Alle Befehle unten laufen aus der
Repository-Wurzel, sofern nicht anders angegeben.

| Datei | Ort | Versioniert | Inhalt |
| --- | --- | --- | --- |
| `google-services.json` | `app/`, `wear/` | ja | Firebase-Projektkennung der Android-Apps; kein Geheimnis |
| `local.properties` | `project/plansync/` | nein | Android-SDK-Pfad, von Android Studio erzeugt |
| `keystore.properties` | `.local/plansync/` | nein | entsteht nur kurzlebig beim signierten Build; Format in der [Signieranleitung](../../docs/SIGNIERUNG.md#gradle-einbindung) |
| `.env.local` | `web/` | nein | öffentliche Firebase-Werte der Web-App |
| `.env.example` | `web/` | ja | Vorlage mit Platzhaltern |

```powershell
npm ci --engine-strict --prefix project/plansync/web
npm run setup:firebase --prefix project/plansync/web
npm ci --engine-strict --prefix project/plansync/firebase/tests
npm ci --engine-strict --prefix project/plansync/firebase/functions
```

`setup:firebase` lädt die öffentliche Konfiguration von
`https://plansync-2b78f.web.app/__/firebase/init.json`, prüft Projektkennung und
Vollständigkeit und lässt eine vorhandene `.env.local` unverändert. Die Werte
landen im ausgelieferten JavaScript; der Schutz der Daten kommt aus den
Firestore-Regeln.

Nach Änderungen an den Firebase-Apps werden die `google-services.json` aus der
Firebase Console neu geladen. Für das Paket `de.solvex.plansync` ist dort der
Release-Fingerabdruck SHA-1 `0B:B1:0D:EE:3F:9A:A8:51:E3:8D:1D:86:76:22:E0:51:25:CB:70:64`
hinterlegt; der SHA-256-Wert steht zentral in
`project/tools/android-release/certificate.sha256`.

## Aufbau

| Ordner | Inhalt |
| --- | --- |
| `app/` | Android-Smartphone-App |
| `wear/` | Wear-OS-App |
| `core/model/` | gemeinsame Dienstplan- und Zeitmodelle (`:core-model`) |
| `build-logic/` | Convention Plugins für Ausgabeorte und die Aufnahme der Store-Bilder |
| `web/` | Browser-App (React, Vite) |
| `firebase/` | Firestore-Regeln, Indizes, Cloud Functions und Regeltests |
| `tools/` | Emulatorprüfung |
| `contracts/` | gemeinsame Vertragsdateien für App, Uhr, Web und Functions |
| `docs/` | Architektur, Datenformat und Design |

`contracts/schichtarten.json` und `contracts/arbeitszeit-faelle.json` sind der
maschinenlesbare Teil des [Datenformats](DATENFORMAT.md); Tests in Android, Web
und Functions lesen sie.

## Bauen

```powershell
.\project\plansync\gradlew.bat -p project\plansync assembleDebug
npm run build --prefix project/plansync/web
```

Alle Ausgaben liegen unter `build/plansync/`, der Web-Build unter
`build/plansync/web/`.

## Prüfen

```powershell
.\project\plansync\gradlew.bat -p project\plansync lint testDebugUnitTest assembleDebug
npm run test:build --prefix project/plansync/web
npm run test:changed --prefix project/plansync/web
npm run test:changed --prefix project/plansync/firebase/functions
npm run test:changed --prefix project/plansync/firebase/tests
```

Die npm-Pakete `web`, `firebase/functions` und `firebase/tests` führen ihre
Funktionstests in `tests/funktionen/<einheit>/` über den gemeinsamen Testrunner;
die Regeltests in `firebase/tests` laufen eingebettet in die Emulatoren.
`test:build` umfasst Lint und Produktions-Build der Web-App.

`testDebugUnitTest` enthält den gemeinsamen Android-Grundtest aus
`project/tools/android-grundtest/`, eingebunden über
`project/gradle/android-grundtest.gradle`; die Kernaktionen sind
`SchichtKernaktion` (App) und `DienstplanKernaktion` (Uhr). Die Funktionstests
von App, Uhr und `:core-model` liegen in `de.solvex.plansync.funktionen.<einheit>`;
Einheiten und Pfade stehen in [`testplan.json`](../testplan.json), der Aufruf in der
[gemeinsamen Entwicklung](../../docs/ENTWICKLUNG.md#teststufen-und-gemeinsame-bausteine).
`ShiftVertragTest` in `:core-model` schützt den gemeinsamen Vertrag mit Web-App und
Functions und läuft bei jedem Prüflauf. Die Regeltests
benötigen ein JDK in `JAVA_HOME`. `npm run test:acceptance` in `firebase/tests`
führt die Abnahme (Stufe 4) aus `tests/abnahme/` gegen die Emulatoren aus: die
Web-App im Browser und, mit benanntem Uhr-Emulator, die Gerätetests der Uhr.

### Gerätetests (Stufe 4)

Die Gerätetests der App laufen über den gemeinsamen Baustein
`project/tools/run_device_tests.py`. Er startet eine schreibgeschützte Instanz
von `Galaxy_S25_Ultra` an Port 5582 innerhalb der Firebase-Emulatoren (Projekt
`demo-plansync`), legt vorher mit `npm run test:device:prepare` in
`firebase/tests` (`tests/hilfen/prepare-device-tests.mjs`) die synthetischen Konten an und beendet nur den eigenen
Emulator. Ist der Port belegt, bricht er ab. Vorausgesetzt sind `ANDROID_HOME`
und die installierten Node-Abhängigkeiten in `firebase/functions/` und
`firebase/tests/`.

```powershell
python -B project/tools/run_device_tests.py --area plansync --avd Galaxy_S25_Ultra
```

Die Gerätetests der Uhr gehören zur Abnahme in `firebase/tests`: `Galaxy_Watch`
an Port 5584 starten, `:wear:assembleDebug` und `:wear:assembleDebugAndroidTest`
bauen, dann

```powershell
$env:PLANSYNC_WEAR_SERIAL = "emulator-5584"
npm run test:acceptance --prefix project/plansync/firebase/tests
```

Ohne `PLANSYNC_WEAR_SERIAL` meldet die Abnahme den Uhrlauf als übersprungen.
Uhr- und Browserprüfung arbeiten mit `demo-plansync-rules-test` und
synthetischen Konten; Installationen betreffen nur den Hauptbenutzer der
eigenen Emulatoren.

### Abnahme

Vor jedem Release am signierten Release-Build abhaken, auf `Galaxy_S25_Ultra` und `Galaxy_Watch`. Das Ergebnis steht im Abschlussbericht, nicht im Repository.

- [ ] Frisch installieren: Der Erststart zeigt die Anmeldung, die Einstellungen nennen die Version.
- [ ] Über die vorige signierte Version aktualisieren: Anmeldung und Dienstplan bleiben erhalten.
- [ ] Uhr-APK installieren und koppeln: Dienstplan und Kachel zeigen die aktuellen Schichten.
- [ ] Hell- und Dunkelmodus: Kalender, Schichteditor und Einstellungen sind lesbar.
- [ ] Ohne Netz: Der Dienstplan bleibt sichtbar, Änderungen gleichen sich nach der Wiederverbindung ab.
- [ ] Deinstallieren: Handy- und Uhr-App verschwinden vollständig.

## Vorschau

Die Android- und Web-Vorschauen liegen in `docs/screenshots/` und
`docs/screenshots/web/`. Aufnahme und Regeln stehen in [VORSCHAU](VORSCHAU.md).

## Version und Release

Die führende Version steht in `gradle.properties` als `release.versionName` und
`release.versionCode` und gilt für App und Uhr gemeinsam. Aktuell: `5.0` /
Build `43`. Die gemeinsame Einbindung `project/gradle/android-release.gradle`
erzwingt genau eine Stelle hinter dem Punkt.

```powershell
python project/tools/android-release/build_signed_release.py --area plansync
```

Der Build signiert App und Uhr mit der gemeinsamen Solvex-Signiersicherung,
prüft beide APKs einschließlich Store-Inhalten und legt
`PlanSync_<Version>_APP.apk` und `PlanSync_<Version>_WATCH.apk` ab. Normale
Builds exportieren nichts. Voraussetzungen stehen in der
[Signieranleitung](../../docs/SIGNIERUNG.md).

Die Web-App wird unabhängig davon nur auf ausdrücklichen Auftrag mit
`npm run deploy:hosting` aus `project/plansync/web/` bereitgestellt; siehe
[WEB](WEB.md#ausrollen-auf-firebase-hosting).

## CI

- `plansync-check.yml`: Unit-Tests, Lint und Debug-Builds von App, Uhr und
  `:core-model` über `repository-android-check.yml`.
- `plansync-check-web.yml`: Audit, Tests (`npm test`, `npm run test:changed`)
  sowie Lint und Produktions-Build (`npm run test:build`) der Web-App über
  `repository-web-check.yml`.
- `plansync-check-firebase.yml`: Functions-Syntaxprüfung und -Tests sowie
  Regeltests gegen die Emulatoren.
- `plansync-release.yml`: ruft die drei Prüfwege nacheinander auf, danach Stufe 4:
  die Browser-Abnahme (`test:acceptance`) gegen die Emulatoren und die
  Gerätetests über `repository-device-check.yml`; anschließend baut,
  signiert und veröffentlicht nur bei manuellem Start auf dem Bereichstag
  `plansync/v<Version>`; veröffentlicht genau App- und Watch-APK.

Die App-Gerätetests laufen in der CI nur im Release-Weg, die Uhr-Gerätetests nur lokal.
