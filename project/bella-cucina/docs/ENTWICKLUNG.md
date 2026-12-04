# Entwicklung und Prüfen

## Voraussetzungen

- Android Studio, JDK 21 und Android SDK entsprechend der Gradle-Konfiguration.
- Node.js 24 für WebApp, Importdienst und Regeltests.
- Python 3.11 oder neuer für das Rezeptimport-Werkzeug.
- Firebase CLI und Projektzugriff nur für Backend-Verwaltung.

## Einrichtung

Öffne `project/bella-cucina/` in Android Studio als Gradle-Projekt. Alle
Befehle unten laufen aus der Repository-Wurzel.

`app/google-services.json` ist versioniert und enthält kein Geheimnis:
Projekt-ID, Paketname und Android-Schlüssel stecken ohnehin in jeder
ausgelieferten APK. Den Zugriffsschutz leisten die Firestore- und
Storage-Regeln ([FIREBASE](FIREBASE.md)).

Für das Paket `de.solvex.bellacucina` müssen in Firebase die Fingerabdrücke der
tatsächlich verwendeten Signieridentität eingetragen sein. Der Debug-Schlüssel
kann sich zwischen Entwicklungsrechnern unterscheiden. Fingerabdrücke zeigt
`.\project\bella-cucina\gradlew.bat -p project\bella-cucina :app:signingReport`
oder `apksigner verify --print-certs` für eine konkrete APK.

Dienstkonto-Schlüssel, Signierpasswörter und Worker-Secrets bleiben
unversioniert. Die Einrichtung von WebApp und Importdienst steht in
[WEB](WEB.md), die des Importwerkzeugs in [WERKZEUGE](WERKZEUGE.md).

## Aufbau

Die Android-App liegt in `app/`, die Weboberfläche in `web/frontend/`, der
Importdienst in `web/worker/`, das gemeinsame Rezeptschema in `web/shared/`,
Firebase-Regeln und ihre Tests in `firebase/` und das Importwerkzeug in
`tools/rezept-import/`. Technische Struktur: [ARCHITEKTUR](ARCHITEKTUR.md),
Datenformat: [DATENFORMAT](DATENFORMAT.md).

## Bauen

```powershell
.\project\bella-cucina\gradlew.bat -p project\bella-cucina assembleDebug
npm --prefix project/bella-cucina/web/frontend run build
```

Die Android-Ausgabe liegt unter `build/bella-cucina/app/`, die WebApp unter
`build/bella-cucina/web/`.

## Prüfen

```powershell
.\project\bella-cucina\gradlew.bat -p project\bella-cucina lint testDebugUnitTest assembleDebug
npm --prefix project/bella-cucina/web/frontend run test:changed
npm --prefix project/bella-cucina/web/worker run test:changed
npm --prefix project/bella-cucina/firebase/tests run test:changed
python -m unittest discover -s project/bella-cucina/tools/rezept-import -p "test_*.py"
```

`testDebugUnitTest` enthält den gemeinsamen Grundtest aller Android-Apps aus
`project/tools/android-grundtest/`: Die App startet, führt ihre Kernaktion aus
und behält das Ergebnis nach einem Neustart. Die Kernaktion von Bella Cucina merkt ein
lokal gespeichertes Rezept als Favorit (`FavoritKernaktion`). Eingebunden wird er über
`project/gradle/android-grundtest.gradle`.

Die Funktionstests der App liegen in `de.solvex.bellacucina.funktionen.<einheit>`,
die der WebApp, des Importdienstes und der Regeln in `tests/funktionen/<einheit>/`
der npm-Pakete (node:test in TypeScript, ohne Übersetzung; relative Importe
tragen deshalb ihre Dateiendung). Einheiten und Pfade stehen in [`testplan.json`](../testplan.json), der Aufruf in der
[gemeinsamen Entwicklung](../../docs/ENTWICKLUNG.md#teststufen-und-gemeinsame-bausteine).

Die Regeltests benötigen JDK 21 für den Firestore-Emulator. Abhängigkeiten,
Audits und die interne R8-Paketprüfung stehen in
[ABHAENGIGKEITEN](ABHAENGIGKEITEN.md).

### Abnahme

Vor jedem Release am signierten Release-Build abhaken, auf `Galaxy_S25_Ultra`. Das Ergebnis steht im Abschlussbericht, nicht im Repository.

- [ ] Frisch installieren: Der Erststart zeigt die Rezeptliste, das Impressum nennt die Version.
- [ ] Über die vorige signierte Version aktualisieren: Rezepte, Favoriten und Fotos bleiben erhalten.
- [ ] Rezept als Favorit merken, App beenden und neu öffnen: Der Favorit bleibt.
- [ ] Hell- und Dunkelmodus: Rezeptliste, Rezeptansicht und Kochmodus sind lesbar.
- [ ] Ohne Netz: Lokale Rezepte öffnen; Import und Cloudfunktionen melden sich verständlich.
- [ ] Deinstallieren: Die App verschwindet vollständig.

## Vorschau

Die Android-Vorschauen (Store-Bilder) liegen in `docs/screenshots/store/`, die Web-Vorschau in
`docs/screenshots/web/`. Aufnahme und Aktualisierung stehen in [VORSCHAU](VORSCHAU.md).

## Version und Release

Die führende Produktversion steht in `gradle.properties` als `release.versionName`. Aktuell: `1.0` / Build `1`.

```powershell
python project/tools/android-release/build_signed_release.py --area bella-cucina
```

Das Werkzeug fragt das Passwort der verschlüsselten Signiersicherung verdeckt ab,
prüft die Signieridentität und baut die Release-APK nach
`build/bella-cucina/app/outputs/apk/release/`. Schlüssel und
`.local/bella-cucina/keystore.properties` entstehen nur vorübergehend und werden auch nach Fehlern
entfernt. Voraussetzungen stehen in der [Signieranleitung](../../docs/SIGNIERUNG.md); die
Releases-Ablage füllt Brieftaube aus den veröffentlichten GitHub-Releases.

## CI

`bella-cucina-check.yml` prüft App, WebApp, Importdienst und die
Firebase-Regeln gegen den Emulator über die gemeinsamen Prüfabläufe
`repository-android-check.yml`, `repository-web-check.yml` und
`repository-firebase-check.yml`. `bella-cucina-release.yml` ruft diesen Prüfweg auf und baut,
signiert und veröffentlicht einen Release nur bei manuellem Start auf dem
Bereichstag `bella-cucina/v<Version>`.
