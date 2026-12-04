# Vorschau

## Android-Aufnahmen

Die Store-Screenshots der Handy-App liegen in `docs/screenshots/store/` und entstehen
nicht von Hand. Vom Repository-Stamm mit angeschlossenem Gerät oder Emulator:

```powershell
.\project\solvex\gradlew.bat -p project\solvex :app:captureStoreScreenshots
```

Der Task startet den instrumentierten Test `StoreScreenshotTest` unter
`app/src/androidTest/java/de/solvex/store/screenshots/`. Er rendert die
zustandsfreien Screen-Composables mit erfundenen Daten, braucht weder Anmeldung
noch Firebase und liefert bei jedem Lauf dasselbe Bild. Die Bilder werden als
WEBP mit Qualität 90 nach `docs/screenshots/store/` geholt und ersetzen dort die
vorhandenen Bilder.

`captureStoreScreenshots` und `assembleDebug`/`assembleRelease` laufen in
getrennten Gradle-Aufrufen: Gradle erfasst die Eingaben beim Aufbau des
Task-Graphen, `generateScreenshotAssets` sähe sonst noch den alten Ordnerstand.

## Ordnerregeln

Der Task `generateScreenshotAssets` des gemeinsamen Bausteins
[android-store-inhalte](../../docs/ENTWICKLUNG.md#store-inhalte) kopiert die Bilder beim Build nach
`assets/store-screenshots/`; das Dashboard übernimmt sie beim APK-Upload (siehe
[BETRIEB](BETRIEB.md#screenshots-aus-der-apk)).

- **Reihenfolge:** alphabetisch nach Dateiname, deshalb `01_`, `02_` …
- **Formate:** `.png`, `.jpg`, `.jpeg`, `.webp`; Groß- und Kleinschreibung egal.
- **Höchstzahl:** 8 Bilder. Weitere nennt der Build im Log und verwirft sie.
- **Umlaute** im Dateinamen werden umgeschrieben (`Übersicht` → `uebersicht`).
- **Größe:** Das Dashboard rechnet vor dem Hochladen auf höchstens 1440 × 2560
  herunter.
- **Gelöscht ist gelöscht:** Der Zielordner wird bei jedem Build neu aufgebaut.

## Wear-OS-App

`wear` übernimmt Bilder aus `docs/screenshots/store/wear/`, hat aber keinen
Aufnahme-Task, und es sind keine Watch-Screenshots hinterlegt. Bilder für die
Watch-App gehören nach `docs/screenshots/store/wear/`. Ohne Bilder lässt das
Dashboard die Screenshots des Eintrags unverändert.

## Web-Dashboard

Die Vorschauen des Windows-Katalogs liegen in `docs/screenshots/web/`; ihr
Aufnahmeweg steht in [WINDOWS](WINDOWS.md#lokale-prüfung-und-vorschauaufnahmen).
