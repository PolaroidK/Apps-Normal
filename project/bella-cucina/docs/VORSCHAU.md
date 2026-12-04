# Vorschau

## Android-Store-Screenshots

Die Bilder in `project/bella-cucina/docs/screenshots/store/` landen beim Build in der APK
(`assets/store-screenshots/`) und ersetzen beim Hochladen die Bilderreihe des
Store-Eintrags. Sie werden **nicht von Hand** erstellt oder hochgeladen.

### Aufnehmen

Emulator starten und aus der Repository-Wurzel ausführen:

```powershell
.\project\bella-cucina\gradlew.bat -p project\bella-cucina :app:captureStoreScreenshots '-PscreenshotDevice=emulator-5582' '-PstoreScreenshotsOutput=../../build/bella-cucina/verified-store-screenshots'
```

Der Task startet `StoreScreenshotTest`, der die Screens mit erfundenen Daten
rendert, und holt alle acht Bilder zunächst in den gewählten Prüf-Ausgabeordner. Die Kennung mit `adb devices` bestimmen. Der Task akzeptiert ausschließlich einen ausdrücklich gewählten Emulator und installiert nur dort. Unter PowerShell die vollständigen `-Pname=wert`-Argumente in Anführungszeichen setzen.

Ohne `-PstoreScreenshotsOutput` ist das Ziel `project/bella-cucina/docs/screenshots/store/`. Bestehende Quellbilder werden erst nach vollständiger Übertragung und Formatprüfung in den Betriebssystem-Papierkorb verschoben. Steht dieser im aufnehmenden Prozess nicht zur Verfügung, einen neuen Ausgabeordner verwenden und die geprüften Bilder anschließend kontrolliert übernehmen.

**Aufnehmen und Bauen sind zwei getrennte Aufrufe.** Gradle erfasst die Eingaben
beim Aufbau des Task-Graphen; stünde `captureStoreScreenshots` im selben Aufruf
wie ein `assemble`-Ziel, packte der Build noch den alten Stand ein.

### Regeln

- Höchstens **8 Bilder**, als **WEBP mit Qualität 90**. Jedes Bild liegt in jeder
  ausgelieferten APK.
- Die **führende Nummer** im Dateinamen bestimmt die Reihenfolge im Store.
- **Nur erfundene Daten.** Der Test rendert die Composables direkt und braucht
  weder Anmeldung noch Firebase.
- **Die Bilder werden angesehen**, bevor sie als fertig gelten. Ein leeres oder
  falsch eingefärbtes Bild fällt sonst erst im Store auf.
- Ändert sich die Oberfläche sichtbar, werden die Bilder **im selben
  Arbeitsschritt** neu aufgenommen.

Die Dokumentation liegt außerhalb des Bilderordners; in die APK gelangen nur die Bilder.

## Web-Vorschau

Chrome installieren und im Frontend die Entwicklungsabhängigkeiten mit `npm ci`
einrichten. Aus der Repository-Wurzel:

```powershell
npm --prefix project/bella-cucina/web/frontend run capture:preview
```

Der headless gestartete Browser verwendet einen frischen Kontext und zwei
synthetische Rezepte in einer isolierten IndexedDB. Sämtliche externen Anfragen
bleiben blockiert. Der Ablauf prüft den Offline-Neustart, vier mitgelieferte
Schriftdateien und beide Schriftlizenzen. Die Aufnahmen entstehen unter `build/bella-cucina/web-preview/`: `web-preview.png` zeigt die Desktopansicht, `web-mobile.png` die Mobilansicht, die zusätzlich auf horizontalen Überlauf geprüft wird. Nach Sichtprüfung ersetzt `web-preview.png` die Vorschau in `project/bella-cucina/docs/screenshots/web/`. Mit `BELLA_PREVIEW_OUTPUT` lässt sich ein anderer Ausgabeordner wählen.
