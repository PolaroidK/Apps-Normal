# Store-Inhalte und Emulator-Aufnahmen

Die Store-Inhalte erzeugt der gemeinsame Baustein [android-store-inhalte](../../docs/ENTWICKLUNG.md#store-inhalte). Android oder Google Play verlangen diese zusätzlichen Dateien nicht. Es gibt ein Smartphone-Modul und keine Watch-App. Der tatsächliche Import in einen externen Katalog ist eine separate Prüfung.

## Führende Quellen

| Inhalt | Quelle | Task | APK-Eintrag |
| --- | --- | --- | --- |
| Beschreibung | Abschnitt `## Beschreibung` in `UEBERBLICK.md` | `generateDescriptionAsset` | `assets/store-description.txt` |
| Aktuelle Änderungen | Oberster Versionsabschnitt in `CHANGELOG.md` | `generateChangelogAsset` | `assets/changelog.txt` |
| Store-Icon | `project/instasave/app/src/main/res/drawable-nodpi/instasave_icon.png` | `generateStoreIconAsset` | `assets/store-icon.png` |
| App-Aufnahmen | `project/instasave/docs/screenshots/store/*.webp` | `generateScreenshotAssets` | `assets/store-screenshots/01-start.webp` … |

Das Marken-PNG `instasave_icon.png` ist die einzige Icon-Quelle: Es dient als Vordergrund des adaptiven Launcher-Icons und als Store-Icon; `app/build.gradle.kts` übergibt es dem Baustein als `storeIcon`. Die breite Kopfgrafik des Überblicks (`assets/branding/readme-header.svg`) liegt außerhalb der APK.

## Aufnahme vorbereiten

Die Aufnahmen entstehen auf dem gemeinsamen Handy-Emulator `Galaxy_S25_Ultra` (Android 37, 1440 × 3120 Pixel); Anlage und Einstellungen stehen in der [gemeinsamen Entwicklung](../../docs/ENTWICKLUNG.md#emulatoren). Python-Pakete installieren: `python -m pip install -r project/instasave/tools/requirements.txt`.

Den Emulator ohne sichtbares Fenster starten; der Port muss frei sein:

```powershell
& "$env:ANDROID_HOME/emulator/emulator.exe" -avd Galaxy_S25_Ultra -port 5582 -no-window -no-audio -no-snapshot -gpu swiftshader -timezone Europe/Berlin
$env:ANDROID_SERIAL = 'emulator-5582'
& "$env:ANDROID_HOME/platform-tools/adb.exe" -s $env:ANDROID_SERIAL shell getprop sys.boot_completed
```

Erst weiterarbeiten, wenn `sys.boot_completed` den Wert `1` meldet. `ANDROID_SERIAL` wird nie aus der Reihenfolge angeschlossener Geräte abgeleitet. Der Aufnahmehelfer akzeptiert ausschließlich eine ausdrücklich gesetzte Emulator-Seriennummer und prüft zusätzlich `ro.kernel.qemu=1`. Jede Installation und Instrumentierung wird auf Benutzer 0 dieses Emulators begrenzt. Das persönliche Galaxy wird dabei nicht angesprochen.

## Echte App-Aufnahmen erzeugen

Im Repository-Stamm unter PowerShell:

```powershell
$env:STORE_SCREENSHOT_REVIEW_ONLY = '1'
.\project\instasave\gradlew.bat -p project\instasave captureStoreScreenshots
```

Der Task baut die getrennte Aufnahme-App `de.solvex.instasave.screenshots` und ihre Instrumentierung. `StoreScreenshotTest` öffnet die tatsächliche `MainActivity`; alle Oberflächen, Farben, Schriftzüge, Rahmen und Navigation stammen aus dem regulären App-Code. `SyntheticMedia` erzeugt eigene PNG-Bilder und lokale H.264-Clips in Hoch- und Querformat. Android DownloadManager verwaltet die künstlichen abgeschlossenen Testdownloads. Es werden keine Konten, fremden Videos oder externen Download-Dienste verwendet.

Die Instrumentierung prüft Start, vier Galeriekacheln, echte Videowiedergabe, Pause, Suchen, Fortsetzen, Querformat, Fotoansicht und Navigation. Danach liegen vier über UiAutomation aufgenommene WEBP-Dateien mit Qualität 90 im ausgegebenen Kandidatenordner unter `build/instasave/work/store-capture/`. Der Satz enthält Startseite, Galerie, Player und Fotoansicht. Deutsch, 24-Stunden-Format und eine bereinigte Statusleiste werden im isolierten Testumfeld eingestellt.

Alle vier Bilder auf Lesbarkeit, vollständigen Inhalt, Theme, Navigation und unerwünschte Kontodaten prüfen. Dann den konkret ausgegebenen Kandidatenordner übernehmen:

```powershell
python -X utf8 project/instasave/tools/capture_store_screenshots.py --repository project/instasave --accept build/instasave/work/store-capture/candidate-ORDNER
```

Ersetzte eigene Bilddateien werden über den Betriebssystem-Papierkorb entfernt. Das Aufnahmeprotokoll `contracts/store-screenshots.json` dokumentiert Image, Qualität, Bild-Digests und den Oberflächenquellstand; es wird nicht in die APK übernommen. Ohne `STORE_SCREENSHOT_REVIEW_ONLY=1` übernimmt der Aufnahmetask den vollständig erzeugten und automatisch geprüften Bildsatz direkt. Die visuelle Prüfung bleibt erforderlich.

## Anschließend neu paketieren

Aufnahme und endgültiges Paketieren sind getrennte Gradle-Aufrufe. Nach erfolgreicher Aufnahme und Sichtprüfung den [offiziellen lokalen Signierweg](../../docs/SIGNIERUNG.md) ausführen. Er baut die APK und prüft, dass Changelog, Store-Icon und Beschreibung enthalten sind. Ein weiterer gemeinsamer Aufruf von Aufnahme und Paketierung wird nicht als Nachweis frischer Bilder verwendet.

## Optimierte Release-Laufzeit prüfen

AGP 9.5.1 aktiviert im Release-Build `optimization { enable = true }`. Laut [Android-Dokumentation](https://developer.android.com/topic/performance/app-optimization/enable-app-optimization) umfasst dies Codeoptimierung, Ressourcenoptimierung und die optimierenden Android-Standardregeln. Die enge Regel in `src/main/keepRules/webview.keep` erhält den JavaScript-Aufrufnamen der nativen WebView-Schnittstelle. Es gibt keine pauschalen Keep- oder Warnungsunterdrückungsregeln. Die vier Store-Inhalte und Parser-Assets bleiben erhalten.

Für die Release-Instrumentierung denselben leeren Emulator nutzen. Im Repository-Stamm:

```powershell
$env:ORG_GRADLE_PROJECT_storeTestBuildType = 'release'
python project/tools/android-release/build_signed_release.py --area instasave --tasks assembleRelease assembleReleaseAndroidTest
```

Nach dem signierten Build die Release-APK und die gleich signierte Test-APK ausschließlich dort installieren. Eine ältere debug-signierte Test-App muss gegebenenfalls zuvor von diesem Emulator entfernt werden:

```powershell
$adb = "$env:ANDROID_HOME/platform-tools/adb.exe"
if ($env:ANDROID_SERIAL -notmatch '^emulator-\d+$' -or (& $adb -s $env:ANDROID_SERIAL shell getprop ro.kernel.qemu).Trim() -ne '1') { throw 'Ausschließlich den ausgewählten isolierten Emulator verwenden.' }
& $adb -s $env:ANDROID_SERIAL uninstall --user 0 de.solvex.instasave.storetest
& $adb -s $env:ANDROID_SERIAL install --user 0 -r build/instasave/app/outputs/apk/release/app-release.apk
& $adb -s $env:ANDROID_SERIAL install --user 0 -r -t build/instasave/app/outputs/apk/androidTest/release/app-release-androidTest.apk
& $adb -s $env:ANDROID_SERIAL shell am instrument --user 0 -w -e mode release-smoke de.solvex.instasave.storetest/de.solvex.instasave.testing.StoreScreenshotTest
Remove-Item Env:ORG_GRADLE_PROJECT_storeTestBuildType
```

Nur `store_status=passed` mit `INSTRUMENTATION_CODE: -1` bestätigt diese Laufzeitprüfung. Dabei werden künstliche Medien in der isolierten Release-Installation angelegt, keine Store-Screenshots übernommen. Zusätzlich ersetzt `ParserBridgeFixture` HTTPS-Verbindungen nur im Instrumentierungsprozess durch eine leere synthetische Facebook-Seite. Die wirkliche Startseitenaktion muss die optimierte WebView-Brücke aufrufen und das passende Ergebnis ohne Medien anzeigen. Der Zähler bestätigt den nativen Aufruf; es findet kein externer HTTP-Aufruf statt. Dies ersetzt keinen echten Downloadtest gegen Instagram oder Facebook und keinen Importtest des externen Katalogs.

R8 wird anhand des tatsächlich ausgeführten `minifyReleaseWithR8`, des zugehörigen Mappings und der effektiven Regeln geprüft. Die ausgeführten Aufgaben `convertShrunkResourcesToBinaryRelease` und `optimizeReleaseResources` sowie die Ressourcenberichte gehören zur Ressourcenprüfung. Der Signierhelfer sichert diese Diagnosen geschützt und per APK-Digest zugeordnet außerhalb des Projekts. Debug- und Aufnahme-Builds bleiben unoptimiert. Paketkennung und Solvex-Identität werden beibehalten.
