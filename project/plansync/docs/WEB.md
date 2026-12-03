# PlanSync Web

React-/Vite-Oberfläche für PlanSync. Sie arbeitet mit derselben Firestore-
Datenbank wie die Android- und die Wear-App; Pfade und Felder stehen im
[Datenformat](DATENFORMAT.md), der Aufbau in der
[Architektur](ARCHITEKTUR.md#aufbau-der-web-app), die Vorschaubilder in
[VORSCHAU](VORSCHAU.md#web-app).

## Einrichtung

Node.js 24.12 oder neuer; Befehle im Verzeichnis `project/plansync/web` ausführen:

```powershell
npm run setup:firebase
npm ci --engine-strict
```

`.env.local` entsteht aus der öffentlichen Konfiguration des bestehenden
Firebase-Projekts; eine vorhandene Datei bleibt geschützt. Für eigene Projekte
dient `.env.example` als Vorlage. `VITE_FIREBASE_MEASUREMENT_ID` ist optional.
`.env.local` ist ignoriert und darf nicht committet werden.

## Befehle

```powershell
npm run dev
npm run build
npm run test:build
npm run test:changed
```

Der Produktions-Build wird nach `build/plansync/web/` im Repository-Stamm geschrieben.

## Ausrollen auf Firebase Hosting

Eine Bereitstellung erfolgt nur auf ausdrücklichen Auftrag.

```powershell
npm run deploy:hosting
```

Der Befehl führt Lint, Tests und Produktions-Build aus und rollt danach nur
Firebase Hosting aus – niemals Firestore-Regeln oder Cloud Functions. Er
verwendet die Firebase CLI aus `project/plansync/firebase/tests` (vorher dort
`npm ci --engine-strict`) und das Standardprojekt aus `project/plansync/.firebaserc`;
ein anderes Projekt mit `npm run deploy:hosting -- --project <id>`. Eine
Anmeldung über `firebase login` mit Zugriff auf das Projekt ist Voraussetzung.

Ein direktes `firebase deploy --only hosting` aus `project/plansync/` schlägt fehl: Die
CLI lehnt den relativen Ausgabepfad `../../build/plansync/web` als außerhalb des
Projektordners ab. `scripts/deploy-hosting.mjs` übergibt deshalb den absoluten
Pfad per `--public`; Header, Rewrites und Cache-Regeln kommen unverändert aus
`project/plansync/firebase.json`. Nach dem Ausrollen die Live-Seite prüfen: Anmeldung,
Speichern, Header und Meldungen zu `Content-Security-Policy-Report-Only` in der
Browserkonsole.

Die Browserprüfung gegen die lokalen Firebase-Emulatoren (`tests/hilfen/firebase-browser.mjs`)
startet die Abnahme in `project/plansync/firebase/tests` mit `npm run test:acceptance`.

## Gestaltung

- `src/styles/tokens.css` enthält alle Farben für Hell und Dunkel; die übrigen
  Stylesheets verwenden ausschließlich diese Variablen.
- Die Darstellung folgt dem Profilfeld `isDarkMode`, sonst der Systemeinstellung.
  Reduzierte Bewegung wird berücksichtigt.
- Maße stehen in `rem`. Ab 1600 px Fensterbreite wächst die Grundschrift
  stufenlos mit Breite und Höhe (bis 22 px), sodass die Oberfläche große
  Bildschirme ausfüllt; darunter gilt unverändert 16 px. Ab 1100 px füllt der
  Dienstplan die Fensterhöhe, und „Schicht planen“ steht in der Werkzeugleiste.
- Die Schrift Manrope wird über `@fontsource-variable/manrope` (SIL Open Font
  License 1.1) mit der App ausgeliefert; es gibt keine Anfragen an Schriftdienste.

## Schicht-Editor

- Reihenfolge: Schicht wählen, Tage (einzeln im Dienstplan oder als Zeitraum
  von–bis mit „Wochenende überspringen“), Zeiten, Zusatzangaben; eine
  Zusammenfassung über dem Speichern-Knopf zeigt, was geschrieben wird.
- Nach dem Speichern ist das Formular leer; Homeoffice und Notiz wandern nicht
  in den nächsten Eintrag.
- Ersetzt das Speichern vorhandene Tageseinträge, fragt die App vorher nach.
  Eigene Schichten (`CUSTOM`) bestehen nebeneinander und ersetzen nichts.
- Abwesenheiten (Frei, Urlaub, Krank) sind ganztägig ohne Zeiten, Pause und
  Homeoffice; gespeichert wird 00:00–00:00 wie in der Android-App.
- Gleiche Start- und Endzeit wird abgelehnt (außer Notdienst), wie in der App.
- Zeitfelder sind 24-Stunden-Textfelder; „800“ oder „8:00“ werden ergänzt.

## Hosting-Header

`firebase.json` setzt Schutz-Header gegen Einbetten, MIME-Raten und unnötige
Gerätezugriffe. Die Content-Security-Policy läuft zunächst nur im Beobachtungsmodus
(`Content-Security-Policy-Report-Only`) und blockiert nichts. Erst wenn die
Browserkonsole der veröffentlichten Seite bei Anmeldung, Speichern, Wear-Code und
PDF-Export keine Verstöße meldet, kann der Header in `Content-Security-Policy`
umbenannt werden.
