# Entwicklung und Prüfen

## Voraussetzungen

- Android Studio, JDK 21 und Android SDK 37
- Node.js 24 ab 24.12.0 für Web-Dashboard und Regeltests
- Node.js 24 für Firebase Functions
- JDK 21 auch für die Firebase-Emulatoren; ältere Java-Versionen brechen ohne
  verwertbare Meldung ab
- Firebase CLI für Bereitstellungen

## Einrichtung

Android Studio öffnet `project/solvex/`. Alle Befehle unten laufen aus der
Repository-Wurzel; `-p project/solvex` wählt die Gradle-Build-Wurzel.

```powershell
npm ci --prefix project/solvex/web
npm run setup:firebase --prefix project/solvex/web
npm ci --prefix project/solvex/firebase/functions
npm ci --prefix project/solvex/firebase/rules-tests
npm exec --prefix project/solvex/web -- playwright install chromium
```

`setup:firebase` übernimmt die öffentlich bereitgestellte Firebase-Clientkonfiguration
in die ignorierte `web/.env.local` und überschreibt keine vorhandene
Datei; alternativ dient `.env.example` als Vorlage. `vite.config.js` bricht den
Build ab, wenn eine der Variablen fehlt. Eine neue Variable gehört in dieselbe
Liste und in `.env.example`; Platzhalterwerte umgehen die Sperre nicht.

## Aufbau

| Ordner | Inhalt |
| --- | --- |
| `app/` | Android-Handy-App |
| `wear/` | Wear-OS-App |
| `core/wear-contract/` | gemeinsamer Nachrichtenvertrag beider Android-Ziele |
| `web/` | Verwaltung im Browser (React, Vite) |
| `firebase/` | Functions, Firestore- und Storage-Regeln, Regeltests |
| `tools/` | Hosting-Bereitstellung (`deploy-hosting.mjs`) |
| `docs/` | Architektur, Entscheidungen und Fachdokumente |

Grenzen und Datenfluss stehen in [ARCHITEKTUR](ARCHITEKTUR.md), Datenmodell und
Betrieb in [BETRIEB](BETRIEB.md).

Das APK-Parser-Bundle unter `web/public/vendor/` wird mit
`npm run build:apk-parser` aus dem Lockfile erzeugt; `predev` und `prebuild`
führen das automatisch aus.

## Bauen

```powershell
.\project\solvex\gradlew.bat -p project\solvex assembleDebug
npm run build --prefix project/solvex/web
```

Gradle schreibt nach `build/solvex/<modul>/`, der Web-Build landet in
`build/solvex/web/`.

Beide Release-Builds laufen mit R8 und Ressourcenverkleinerung. Alles, was zur
Laufzeit über Reflexion gesucht wird, MUSS in `proguard-rules.pro` stehen;
`de.solvex.store.domain.model.**` bleibt vollständig erhalten, weil Firestore
mit `toObject` über Feldnamen zuordnet. Ein fehlender Eintrag fällt im Debug-Build
nicht auf. Nach Änderungen an Abhängigkeiten, Datenmodellen oder Keep-Regeln
wird deshalb der Release-Build auf einem Gerät geprüft: Anmeldung, Katalog,
Details, Download und Installation, Bewertungen und Watch-Verbindung.

## Prüfen

```powershell
.\project\solvex\gradlew.bat -p project\solvex lint testDebugUnitTest :core-wear-contract:test assembleDebug
npm run lint --prefix project/solvex/firebase/functions
npm run test:changed --prefix project/solvex/firebase/functions
npm run test:changed --prefix project/solvex/firebase/rules-tests
npm run test:ratings --prefix project/solvex/web
```

- **Grundtest:** `testDebugUnitTest` enthält den gemeinsamen Android-Grundtest aus
  `project/tools/android-grundtest/`, eingebunden über
  `project/gradle/android-grundtest.gradle`; die Kernaktion ist
  `GrundtestKernaktion`.
- **Funktionstests:** Die Funktionstests der App liegen in
  `de.solvex.store.funktionen.<einheit>`; Einheiten und Pfade stehen in
  [`testplan.json`](../testplan.json), der Aufruf in der
  [gemeinsamen Entwicklung](../../docs/ENTWICKLUNG.md#teststufen-und-gemeinsame-bausteine).
  `WearContractTest` in `:core-wear-contract` schützt den Vertrag zwischen
  Handy- und Uhr-App und läuft deshalb bei jedem Prüflauf. Functions und
  Regeltests führen ihre Funktionstests in `tests/funktionen/<einheit>/` über
  den gemeinsamen Testrunner (Einheiten `katalog`, `benachrichtigungen`,
  `einladung`, `regeln`); die Regeltests laufen eingebettet in die Emulatoren.
- **Lint:** `app` und `wear` haben je eine versionierte
  `lint-baseline.xml` bei aktivem `warningsAsErrors`. Jede neue Warnung lässt den
  Build scheitern. `updateLintBaseline` dient nur einem bewussten Abgleich, nicht
  dem Verbergen neuer Befunde. In `app` sind die zeitabhängigen Prüfungen
  `AndroidGradlePluginVersion`, `GradleDependency` und `NewerVersionAvailable`
  abgeschaltet.
- **Regeltests:** Jede Änderung an `firestore.rules` oder `storage.rules` wird von
  einem Testlauf begleitet. Neue Regeln erhalten einen erlaubenden und einen
  verbietenden Fall.
- **Bewertungsseite:** `test:ratings` (`web/tests/hilfen/ratings-production.mjs`) bündelt die echte Bewertungsseite mit der
  Vite-Konfiguration und prüft sie in Headless-Chromium mit synthetischen Daten.
- **Abnahme (Stufe 4):** `test:acceptance` in `firebase/rules-tests` führt gegen die
  lokalen Emulatoren die Abnahme aus `tests/abnahme/` aus: die Admin-SDK- und
  Windows-Katalog-Läufe der Functions (`firebase/functions/tests/abnahme/`), das
  Dashboard und den Windows-Katalog im Browser. Der Release-Weg führt sie parallel zum
  signierten Build aus und veröffentlicht nur, wenn sie grün ist. Lokal braucht der Browserlauf Parser-Fixtures; der
  Fixture-Ordner darf noch nicht existieren:

  ```powershell
  .\project\solvex\gradlew.bat -p project\solvex :app:assembleDebug :wear:assembleDebug
  python -B project/solvex/web/tests/hilfen/make-parser-fixtures.py --output-dir build/solvex/apk-fixtures
  $env:SOLVEX_TEST_APP_APK = 'build/solvex/apk-fixtures/App.apk'
  $env:SOLVEX_TEST_WATCH_APK = 'build/solvex/apk-fixtures/Watch.apk'
  npm run test:acceptance --prefix project/solvex/firebase/rules-tests
  ```

  Alle Emulatoren laufen an Loopback unter `demo-solvex-rules-test`; es gibt keine
  Produktivzugriffe und keine Mails an echte Empfänger. Callables laufen über
  einen lokalen HTTP-Adapter mit dem echten Handler, Nodemailer an einem lokalen
  SMTP-Server. Einzelheiten zur Windows-Prüfung stehen in [WINDOWS](WINDOWS.md).
- **Abhängigkeiten:** `npm audit` je Paket; betroffene transitive Versionen
  werden über `overrides` in der jeweiligen `package.json` ersetzt, nicht über
  `audit fix --force`.

### Abnahme

Vor jedem Release am signierten Release-Build abhaken, auf `Galaxy_S25_Ultra` und `Galaxy_Watch`. Das Ergebnis steht im Abschlussbericht, nicht im Repository.

- [ ] Frisch installieren: Der Erststart zeigt den Katalog, die Einstellungen nennen die Version.
- [ ] Über die vorige signierte Version aktualisieren: Anmeldung und Einstellungen bleiben erhalten.
- [ ] Eine App aus dem Katalog installieren und danach ein Update erkennen und einspielen.
- [ ] Uhr-APK auf der Uhr installieren: Erststart und Verbindung zur Handy-App funktionieren.
- [ ] Hell- und Dunkelmodus: Katalog, App-Details und Einstellungen sind lesbar.
- [ ] Ohne Netz: Der Katalog meldet sich verständlich statt abzustürzen.
- [ ] Deinstallieren: Handy- und Uhr-App verschwinden vollständig.

## Vorschau

Die Store-Screenshots liegen in `docs/screenshots/store/`. Aufnahme und Ordnerregeln
stehen in [VORSCHAU](VORSCHAU.md).

## Version und Release

Die führende Version steht in `gradle.properties` als `release.versionName` und
`release.versionCode` und gilt für Handy- und Watch-App gemeinsam. Aktuell:
`2.7` / Build `33`. Der Build prüft das Schema `<major>.<minor>` mit genau einer
Stelle hinter dem Punkt.

```powershell
python project/tools/android-release/build_signed_release.py --area solvex
```

Der Release-Build signiert Handy- und Watch-APK mit der gemeinsamen
Solvex-Signiersicherung und legt `Solvex_<Version>_APP.apk` und
`Solvex_<Version>_WATCH.apk` ab. Voraussetzungen stehen in der
[Signieranleitung](../../docs/SIGNIERUNG.md).

## CI

- `solvex-check.yml`: Unit-Tests, Lint, Wear-Vertragstest und Debug-Builds
  über `repository-android-check.yml`; Web-Produktionsbuild mit öffentlicher
  Firebase-Konfiguration über `repository-web-check.yml`; als eigene Jobs
  Functions-Lint und Funktionstests, Regeltests, Admin-SDK-Integration sowie der
  allgemeine Browserdurchlauf mit Parser-Fixtures aus aktuellen Debug-APKs.
- `solvex-release.yml`: ruft `solvex-check.yml` auf und baut, signiert und
  veröffentlicht einen Release nur bei manuellem Start auf dem Bereichstag
  `solvex/v<Version>`.
