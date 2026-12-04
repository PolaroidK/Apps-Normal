# Architektur

## Überblick

PlanSync besteht aus einer Smartphone-App, einer Wear-OS-App, einer Web-App und
Firebase-Backendfunktionen. Quellcode und Build-Eingaben liegen unter
`project/plansync/`; alle Gradle- und Web-Ausgaben liegen im Repository-Stamm unter
`build/plansync/`. Die Releases-Ablage füllt Brieftaube aus den veröffentlichten GitHub-Releases.
Android-spezifische gemeinsame Typen liegen in einem fachlich benannten Modul;
Web- und Functions-Code bleiben eigenständige Produktoberflächen außerhalb des
Gradle-Modulgraphen.

## Komponenten

| Bereich | Verantwortung | Abhängigkeiten |
| --- | --- | --- |
| `project/plansync/app` (`:app`) | Smartphone-UI, Navigation, Widgets, Benachrichtigungen und Composition Root | `:core-model`, AndroidX, Firebase, Wearable API |
| `project/plansync/wear` (`:wear`) | Wear-OS-UI, Tile, Complication und Gerätesynchronisation | `:core-model`, Wear AndroidX, Firebase, Wearable API |
| `project/plansync/core/model` (`:core-model`) | Von Smartphone und Uhr gemeinsam genutzte Schicht- und Zeitmodelle | Java Time; vorübergehend Firestore-Annotationen |
| `project/plansync/web/` | React-/Vite-Oberfläche für Dienstplan und Profil | Firebase Web SDK |
| `project/plansync/firebase/functions/` | Serverseitige Firebase-Funktionen | Firebase Admin und Functions SDK |
| `project/plansync/firebase/firestore.rules` | Sicherheitsregeln der gemeinsamen Datenbank | – |
| `project/plansync/build-logic/` | Gradle-Konventionen für Ausgabeorte und die Aufnahme der Store-Bilder | Android Gradle Plugin |

Der Android-Modulgraph ist azyklisch:

```text
:app  ──┐
        ├──> :core-model
:wear ──┘
```

`project/plansync/web/` und `project/plansync/firebase/` sind keine Gradle-Module, stehen nicht in
`project/plansync/settings.gradle.kts` und hängen nicht von Android-Modulen ab. Umgekehrt
baut der Android-Teil ohne Node und ohne Firebase-Werkzeuge.

## Schichten und Datenfluss

Für neue und überarbeitete Android-Funktionen gilt:

```text
Compose UI -> ViewModel/State Holder -> Repository -> Firebase/lokale Datenquelle
                  State/Flow <----------------------|
```

Repositories bilden die öffentliche Grenze der Data-Schicht. Firebase,
Dateisystem, DataStore oder andere konkrete Datenquellen dürfen nicht neu direkt
aus Composables aufgerufen werden. Die Smartphone-ViewModels verwenden `ProfileRepository`, `ScheduleRepository`,
`PartnerRepository`, `AuthenticationService` und `WearPairingRepository`.
`ScheduleSummary` berechnet Arbeitszeit und Urlaub als reine Fachlogik mit
einer explizit prüfbaren Uhrzeit. Die Wear-Activity verdrahtet `WearPlanRepository`
und `WearPlanViewModel`; Profil-/Planabgleich, HTTP-Kopplung und Anzeige sind getrennt.

Die Smartphone-App nutzt `MainActivity` ausschließlich als Android-Einstieg und
übergibt an die Compose-Navigation in `PlanSyncApp`. Die Wear-App besitzt
ebenfalls eine einzelne Activity; Tile, Complication und Datenservice sind
Android-Komponenten mit jeweils eigener Verantwortung.

## Synchronisation

Firebase ist die gemeinsame entfernte Datenquelle für Smartphone, Wear OS und
Web. Welche Sammlungen und Felder es gibt und was zwischen den Teilen
verbindlich ist, steht in [DATENFORMAT](DATENFORMAT.md). Die gekoppelte Uhr liest Schichten und Profildaten direkt aus Firebase. Die Wearable Data Layer API bleibt als gerätenaher Snapshot-Transport vorhanden; sie ersetzt nicht die direkte Anmeldung der Uhr. UI-State wird von State Holdern bereitgestellt; dauerhafte
oder synchronisierte Daten dürfen nicht ausschließlich in Activities oder
Composables gehalten werden.

Für das Watch-Tile ist `WearSnapshotStore` der gemeinsame lokale Speicher.
Hintergrundempfang und Live-Dienstplan ersetzen den vollständigen Stand und
fordern anschließend die Aktualisierung an. `WearSnapshotRefresh` liest bei
Tile-Anfragen unabhängig von der Activity aus Firestore und liefert innerhalb
einer begrenzten Wartezeit einen Offline-Rückfall. Eine zeitgebundene Timeline
entfernt abgelaufene Schichten ohne geöffneten Bildschirm.

## Konfiguration und Sicherheit

### Datenerhalt beim erneuten Verbinden

Partneranfragen werden durch `PartnerLinkRepository` abgewickelt; die reine
Gruppenwahl liegt in `PartnerLinkPolicy`. Die UID der annehmenden Person ist
kein automatischer neuer Speicherpfad. Eine bestehende gemeinsame Gruppe wird
in beiden Anfragerichtungen wiederverwendet. Neben den aktuellen Quellgruppen
werden die Mitgliedspfade unter beiden UIDs geprüft, damit eine frühere
Verbindung auch nach zurückgesetzten Profilverweisen erkennbar bleibt.
Bei mehreren früheren Gruppen hat der gemeinsam aktive Pfad Vorrang; andernfalls
wird nur eine eindeutig belegte gemeinsame Gruppe einer leeren Fehlkopplung
vorgezogen. Unklare Mehrfachbestände werden nicht willkürlich zusammengeführt.

Android und Web ergänzen Anfragen um `requestId`, `fromGroupId` und
`fromHasSchedules`. Profile, Mitgliedschaften und Planbelegung werden vor der
Entscheidung ausdrücklich vom Server gelesen. Ein Wechsel von einem anderen
belegten eigenen Pfad wird mit verständlicher Meldung abgebrochen. Getrennt
belegte Pläne benötigen eine gesondert geplante Zusammenführung; die Kopplung
kopiert, überschreibt und löscht keine Schichten.

Die Annahme prüft das aktuelle Anfragedokument und die Mitgliedschaften erneut
in einer Transaktion. Bestehende Gruppenmetadaten und fremde Mitgliedsdokumente
bleiben unverändert; insbesondere werden `createdAt` und bestehende
`joinedAt` nicht neu gesetzt. Das vermeidet den nach den bestehenden Regeln
verbotenen Schreibzugriff auf ein bereits vorhandenes Partnermitglied.
Beim Anfragenden werden Profilwechsel und Löschen genau dieser angenommenen
Anfrage ebenfalls atomar ausgeführt. Ersetzte Anfragen, eine inzwischen andere
Quellgruppe, entfernte Mitgliedschaften und beendete Sitzungen verhindern eine
verspätete Übernahme. Anfragen älterer Clients ohne Zusatzfelder bleiben
grundsätzlich lesbar; die Belegungs- und Mitgliedschaftsprüfungen gelten trotzdem.

Firestore-Pfade, Schichtdokumente und Sicherheitsregeln bleiben unverändert.
Web und Wear lesen weiterhin dieselbe Gruppe aus dem Benutzerprofil; die
Collection-Group-Abfrage der Uhr verwendet unverändert `syncGroupId`.

Die Regeltests in `project/plansync/firebase/tests/partner-reconnection.test.mjs`
prüfen den erlaubten Transaktionsvertrag, unveränderte Fremdschreibsperren sowie
Web-/Wear-Lesezugriffe. `PartnerReconnectionIntegrationTest` verwendet die
tatsächlichen Android-Repositories mit Demo-Emulatoren: je 334 Einträge von Januar
bis November 2026, wiederholte und umgekehrte Anfragen, zurückgesetzte Profile mit
einer zusätzlichen leeren Fehlgruppe, getrennte belegte Pläne, veraltete und
ersetzte Anfragen, einen Offline-Abbruch sowie die erste Kopplung leerer Konten. Die Web-Browserprüfung
kontrolliert die tatsächlich gespeicherten Anfragefelder und den unveränderten
Profilverweis.

Ein unabhängiges Konto braucht keine Partner-Verknüpfung, um seinen eigenen
Dienstplan zu lesen. Die Registrierung legt zunächst nur das Profil an. Deshalb
erlauben die Firestore-Regeln direkte Leseabfragen unter
`groups/{uid}/members/{uid}/schedule` für genau diese angemeldete UID auch ohne
Gruppen- oder Mitgliedsdokument. Das gilt auch für leere Listen. Fremde
Mitgliedspfade und Gruppen setzen weiterhin eine Gruppenmitgliedschaft voraus;
Schreibrechte und die Regeln für Collection-Group-Abfragen bleiben unverändert.
Android und Web lesen den persönlichen Plan direkt über diesen Pfad. Die Uhr
verwendet weiterhin eine Collection-Group-Abfrage mit Gruppenmitgliedschaft;
Cloud Functions verwenden den privilegierten Admin-Zugang.

Der Regressionstest in `project/plansync/firebase/tests/tests/funktionen/regeln/regeln-firestore.test.mjs` bildet ein
frisch registriertes Einzelkonto neben einer bestehenden Zweiergruppe nach.
Er prüft den ersten leeren Abruf, eigene Schichten sowie verweigerte Fremdzugriffe.

- Android-Firebase-Konfiguration liegt lokal in
  `project/plansync/app/google-services.json` und `project/plansync/wear/google-services.json`.
- Die Web-App liest Firebase-Werte ausschließlich aus `VITE_FIREBASE_*`.
- Die Release-Signierung erhält Schlüssel und `.local/plansync/keystore.properties` nur kurzlebig
  aus der verschlüsselten, Git-ignorierten Sicherung; siehe
  [Signierung](../../docs/SIGNIERUNG.md).
- Cloud-Backup und Geräteübertragung sind für beide Android-Anwendungen
  deaktiviert.
- Die Uhr erhält bei der Kopplung ein Anmeldetoken mit dem Anspruch `wear`. Die
  Firestore-Regeln erlauben diesen Sitzungen Lesezugriffe und die eng begrenzte
  Änderung des eigenen Kopplungsstatus beim Entkoppeln. Schichten und
  Arbeitszeitmodelle schreibt die Uhr nicht.
- Die Wear-Kopplung läuft über zwei Cloud Functions: `createWearPairingCode`
  verlangt ein gültiges ID-Token und legt einen sechsstelligen Zufallscode an;
  `redeemWearPairingCode` ist unauthentifiziert, weil die Uhr vor der Kopplung
  kein Konto besitzt. Geschützt ist er durch den Coderaum, zehn Minuten
  Gültigkeit, Einmaleinlösung und eine Begrenzung auf fünf Fehlversuche je
  Aufrufer in 15 Minuten. Gespeichert wird nur der Hash des Codes.
- CI baut mit der versionierten `google-services.json` beider Android-Module.
  Die Datei enthält kein Geheimnis; der Zugriffsschutz kommt aus den
  Firestore- und Storage-Regeln.

Strukturelle Entscheidungen und bewusst verbleibende Ausnahmen stehen unter
[Entscheidungen](#entscheidungen).

## Arbeitszeitmodelle und Firmenlogos

`WorkTimeRule` und `GermanHolidays` im gemeinsamen Modellmodul bestimmen für
eigene Firmen die zeitlich gültigen Soll- und Abwesenheitsstunden. Die Web-App
setzt denselben Vertrag in `work-time-utils.js` um. Das Profil speichert die
Modellhistorie; atomare Profiländerungen sichern das bisherige Modell vor dem
Anhängen einer neuen Vereinbarung. Android-Auswertungen und PDF-Export verwenden
dieselbe Stundenfunktion. B&O und DB behalten ihre bisherigen Sollzeitregeln.

Firmenlogos werden verkleinert und als PNG-Daten im geschützten Benutzerprofil
abgelegt. App und Web teilen die gespeicherten Daten, ohne öffentliche
Storage-Downloadlinks anzulegen. Einzelheiten und Grenzen stehen in
[DATENFORMAT](DATENFORMAT.md).

## Kalender und Vorschauen

Die Smartphone-Oberfläche verwendet gemeinsame Komponenten für Tageskarten,
Wochenvergleich, Monatskalender und Vollbildeditor. Fehlende Schichtdaten sind
keine freien Schichten. Anzeigenamen und platzabhängige Kurzformen verändern
weder gespeicherte Schichttypen noch die Originalbezeichnungen.

Ansichtswechsel und der Sprung zu heute verwenden `selectCalendarView` auch in
lokalen Vorschauen. Die Zielseite wird ohne Warten auf ein Layout vorgemerkt;
ein ausgeblendeter Pager wird erst mit dem Ansichtswechsel eingebunden. Das
betrachtete Datum bleibt beim Wechsel zwischen Tag, Woche und Monat erhalten.

Lokale Emulator-Vorschauen liegen ausschließlich im Debug-Source-Set. Sie
verwenden die produktiven Bildschirmkomponenten und Navigationselemente mit
lokalen Beispieldaten. Die Vorschau-Activities sind nicht in Release-APKs
enthalten und schreiben keine Daten in Firebase.

## Web-App

Die Web-Authentifizierung ist der äußere Einstieg. Jeder angemeldete Arbeitsbereich
besitzt eine an die UID gebundene Lebensdauer; offene Editoren und Wear-Codes werden
beim Kontowechsel verworfen. Der Dienstplan-Speicher besitzt Profil-, Gruppen- und
Mitgliedsabonnements. Sitzungs- und Mitgliedsgenerationen verwerfen späte Antworten;
ein Gruppenfehler entfernt fremde zwischengespeicherte Pläne und wird angezeigt.
Auch Android beendet alte Abonnements und setzt kontobezogene Zustände zurück.

### Aufbau der Web-App

| Schicht | Ort | Verantwortung |
| --- | --- | --- |
| Einstieg | `src/App.jsx`, `src/PlanSyncWorkspace.jsx` | Anmeldung, Rechtsseiten, Verbindung von Daten, Hooks und Ansichten |
| Daten | `src/data/` | Einziger Zugriff auf Firestore, Auth und den Wear-Kopplungsdienst; Schreibvorgänge feldgleich mit Android |
| Zustand | `src/hooks/` | Editor, Kontoaktionen, Partneranfragen, Meldungen, Farbschema |
| Fachlogik | `src/*-utils.js`, `src/shift-config.js` | Reine Berechnungen ohne React und Firebase, mit Node-Tests |
| Oberfläche | `src/components/` | Je Datei eine Komponente; Profilbereiche unter `components/profile/` |
| Gestaltung | `src/styles/` | Farbtokens für Hell und Dunkel, danach je Bereich ein Stylesheet |

Schichten werden mit Mitgliedseintrag und Gruppe in einem Batch gespeichert;
ein Abbruch hinterlässt keinen halben Stand. Verbindungsfehler (`syncError`)
und Rückmeldungen auf Aktionen werden getrennt angezeigt. Ein neues Einzelkonto
ohne Mitgliedseintrag gilt nicht als Verbindungsfehler; nach dem Annehmen einer
Partneranfrage abonniert die Web-App die Gruppe neu.

Partneranfragen annehmen und ablehnen, Partner trennen und die Uhr entkoppeln
folgen im Browser demselben Ablauf wie `PartnerLinkRepository.kt` und
`ShiftViewModel.kt` (siehe „Datenerhalt beim erneuten Verbinden“). Die reine
Gruppenwahl in `src/partner-link-utils.js` entspricht `PartnerLinkPolicy.kt` und
wird mit denselben Fällen getestet. Offene Anfragen werden auch bei bestehender
Verbindung angezeigt, damit ein erneutes Verbinden möglich ist. Wer im Browser
eine Anfrage sendet, übernimmt nach der Annahme die Gruppe automatisch. Hell- und Dunkeldarstellung folgen dem
gemeinsamen Profilfeld `isDarkMode`; ohne Wert gilt die Systemeinstellung.

Partnercodes werden kryptografisch erzeugt und mit bisher verwendeten Codes,
aktiven Codes und Profilwerten in einer Firestore-Transaktion reserviert. Die
Backend-Regeln bleiben die Berechtigungsgrenze. Eine Bereichslöschung verwendet
eine exklusive Obergrenze am folgenden Tagesbeginn; dessen Mitternachtsschicht
gehört nicht mehr zum gewählten Bereich.

## Cloud Functions

Cloud Functions initialisiert Admin einmal im Einstieg. `notifications.js`
besitzt Benachrichtigungen einschließlich Abstands- und Stapelbremse;
`wear-pairing.js` besitzt HTTP, Authentifizierung, CORS und Kopplung.
`pairing.js` und `schichten.js` bleiben unabhängig prüfbare Regeln.

Die Uhr fragt die Sammlungsgruppe `schedule` nach `syncGroupId` und
`startTimeEpoch` ab. Der dafür nötige zusammengesetzte Index steht in
`project/plansync/firebase/firestore.indexes.json`.

FCM bleibt aus Kompatibilitätsgründen beim bestehenden Token-Vertrag. Firebase
35.2 bietet zusätzlich FID-Registrierungen; ein Umstieg benötigt eine gemeinsame
Backend-Migration. Die gezielte Deprecation-Kennzeichnung erhält hier den
bestehenden Benachrichtigungsweg und schaltet keine Qualitätsprüfung global ab.

## Entscheidungen

### Module und Build-Logik

- **Entscheidung:** Eine Gradle-Build-Wurzel `project/plansync/` mit den
  installierbaren Modulen `:app` und `:wear` und dem gemeinsamen Modell
  `:core-model` (`core/model`). Wiederkehrende Build-Logik liegt als Convention
  Plugin im eingebundenen Build `build-logic/`. `web/` und `firebase/` bleiben
  außerhalb des Gradle-Modulgraphen.
- **Grund:** Der Modulgraph bleibt eindeutig und azyklisch. App und Uhr nutzen
  dieselben stabilen Modelle, ohne voneinander abzuhängen; Signierung,
  Ausgabeorte und Store-Inhalte sind nur einmal definiert.
- **Bewusste Ausnahme:** `Shift` trägt Firestore-Annotationen, damit die
  bestehende Serialisierung kompatibel bleibt. Bei einer grundlegenden
  Überarbeitung der Persistenz wandern Firestore-DTOs und Mapper in ein
  fachliches Data-Modul; `:core-model` hat danach keine Firebase-Abhängigkeit
  mehr.

### Zeitlich gültige Arbeitszeitmodelle

- **Entscheidung:** Eigene Firmen speichern eine versionierte Modellliste
  `workTimeRules` im Profil. Eine Transaktion sichert vor der ersten Änderung
  die bisherige Berechnung als `LEGACY`-Modell und fügt die neue Vereinbarung ab
  einem gewählten Monat hinzu.
- **Grund:** Ein Überschreiben der Wochenstunden würde frühere Auswertungen
  unbemerkt verändern. App und Web verwenden äquivalente reine
  Berechnungsfunktionen mit gemeinsamen Prüffällen.

### Firmenlogo im Profil statt im Storage

- **Entscheidung:** Ein neu kodiertes PNG bis 256 × 256 Pixel und 240.000
  Zeichen liegt im geschützten Profil.
- **Grund:** Für ein einzelnes kleines Bild entsteht keine zweite
  Bildinfrastruktur. Speichern, Ersetzen und Entfernen laufen atomar mit dem
  Profil, ohne verwaiste Storage-Objekte oder öffentliche Downloadtokens.

## Bekannte Grenzen

- `ShiftViewModel` ist eine Sammelklasse. Reine Berechnungen sind
  herausgelöst, die Zuständigkeiten darin noch nicht getrennt.
- Die Keep-Regeln für R8 sind auf das Nötige beschränkt. Ein Release-Build auf
  Handy und Uhr wird nach jeder Abhängigkeitsaktualisierung von Hand geprüft.
- Zwei bekannte Abweichungen zwischen App, WebApp und Functions stehen in
  [DATENFORMAT](DATENFORMAT.md#bekannte-abweichungen-zwischen-den-teilen).
