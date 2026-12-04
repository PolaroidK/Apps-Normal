# Vorschau

## Android-App

Die Store-Screenshots liegen in `docs/screenshots/store/` und wandern beim Bauen als
`assets/store-screenshots/` in die APK. Das Dashboard des Solvex Store übernimmt
sie beim Hochladen; die Reihenfolge ergibt sich aus der führenden Nummer im
Dateinamen, höchstens 8 Bilder.

Die Bilder werden nicht von Hand abgelegt, sondern vom Repository-Stamm auf
einem ausdrücklich gewählten Emulator aufgenommen:

```powershell
$env:ANDROID_SERIAL = "emulator-5582"
.\project\plansync\gradlew.bat -p project\plansync :app:captureStoreScreenshots
```

Der Task prüft die Emulator-Seriennummer, installiert die Debug-APK nur für
dessen Hauptbenutzer, startet `StoreScreenshotTest` und holt die Bilder als WEBP
mit Qualität 90 ab. Erst wenn alle neuen Bilder vorliegen, werden die vorhandenen
ersetzt; deren vorheriger Stand bleibt im Task-Verzeichnis unter `build/`, ein
fehlgeschlagener Austausch wird zurückgesetzt. Aufnehmen und Bauen sind zwei
getrennte Gradle-Aufrufe, sonst packt der Build noch den alten Stand ein.

Die acht Aufnahmen zeigen Tagesplan, Wochenvergleich, Arbeitszeitauswertung,
die Einstellungsseite mit Arbeitszeitmodell, den Editor einer eigenen Firma,
B&O-Vorgaben sowie den Monatskalender im Hoch- und Querformat. Sie verwenden
produktive Bildschirmkomponenten mit erfundenen Daten. Ändert sich die
Oberfläche sichtbar, werden die Bilder im selben Arbeitsschritt neu aufgenommen
und angesehen.

## Web-App

Die Bilder unter `docs/screenshots/web/` entstehen aus den produktiven Komponenten
`DashboardHeader` und `CalendarView`. Die Vorschau unter `web/tests/hilfen/preview/`
verwendet feste Beispieldaten für Mara und Leon und dieselbe Monatsberechnung
wie die App. Sie importiert keine Datenschicht, liest keine `.env.local` und
benötigt weder Anmeldung noch Firebase-Emulatoren.

In `project/plansync/web` nach `npm ci --engine-strict` starten:

```text
node scripts/preview-screenshots.mjs
```

Der Server bindet ausschließlich an `127.0.0.1:5180`. Im Browser diese Ansichten
als JPEG-Bildschirmaufnahme ohne Browserrahmen aufnehmen:

| Datei | Adresse | CSS-Viewport: Breite × Höhe |
| --- | --- | --- |
| `docs/screenshots/web/01-dienstplan-desktop.jpg` | `http://127.0.0.1:5180/` | 1280 × 900 |
| `docs/screenshots/web/02-dienstplan-dunkel.jpg` | `http://127.0.0.1:5180/?mode=dark` | 1280 × 900 |
| `docs/screenshots/web/03-dienstplan-mobil.jpg` | `http://127.0.0.1:5180/` | 390 × 844 |

Die mobile Aufnahme zeigt den sichtbaren Ausschnitt einer vertikal scrollenden
Seite. Vor dem Ersetzen alle Bilder auf Namen, Schichtarten, Markenzeichen,
Lesbarkeit und Überlauf prüfen. Die Vorschau gehört nicht zum Produktions-Build.
