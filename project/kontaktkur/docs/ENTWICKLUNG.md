# Entwicklung und Prüfen

## Voraussetzungen

- JDK 21
- Android SDK mit Plattform 37 und Build Tools 37.0.0
- Für den Emulatorlauf mit einem PC: Windows mit .NET 10 SDK und dem Repository Windows-Programme

## Einrichtung

Android Studio öffnet den Ordner `project/kontaktkur/`. `ANDROID_HOME` muss auf das SDK zeigen; alternativ erzeugt Android Studio eine ignorierte `project/kontaktkur/local.properties`. Alle Befehle unten laufen aus der Repository-Wurzel.

## Aufbau

Die App liegt in `app/`, der Protokollvertrag in `contracts/protokoll.json`. Er ist bytegleich mit der führenden Fassung in Windows-Programme (`project/kontaktkur/contracts/protokoll.json`, Baustein `vertrag-kontaktkur`); geändert wird er nur dort.

- `MainActivity`: Kopplung aus QR-Code oder Deep Link, Berechtigungen, Start des Dienstes.
- `dienst`: `VerbindungsDienst` hält die Verbindung als Vordergrunddienst vom Typ `connectedDevice` und verbindet nach Abbrüchen von selbst neu, sofort bei neuem WLAN und sonst mit Pausen bis zu einer Minute; `StartEmpfaenger` nimmt sie nach Neustart und App-Update wieder auf. Nur „Trennen“ beendet sie.
- `verbindung`: Kopplung, TLS 1.3 mit angeheftetem Zertifikatsfingerabdruck, Sitzung mit Ping.
- `protokoll`: Nachrichten und JSON nach dem Vertrag, Rahmen mit Längenpräfix.
- `kontakte`: Lesen von Rohkontakten, Datenzeilen und Gruppen sowie das Anwenden geprüfter Änderungspakete in einem Batch, einschließlich Anlegen, Umbenennen und Löschen selbst angelegter Gruppen.
- `ui` und `ui/design`: Seite und Designsystem; die Farbwerte entsprechen `Styles/Farben.*.xaml` im Windows-Programm.

## Bauen

```powershell
.\project\kontaktkur\gradlew.bat -p project\kontaktkur assembleDebug
```

Die Debug-APK entsteht unter `build/kontaktkur/app/outputs/apk/debug/`. Debug-Builds benötigen keine privaten Schlüssel.

## Prüfen

```powershell
.\project\kontaktkur\gradlew.bat -p project\kontaktkur testDebugUnitTest lintDebug assembleDebug assembleRelease
```

`testDebugUnitTest` enthält den gemeinsamen Android-Grundtest; die Kernaktion ist `KoppelnUeberLink`. Die Funktionstests liegen in `de.solvex.kontaktkur.funktionen.<einheit>`; die Sitzungstests verbinden sich über TLS 1.3 mit einem nachgebildeten PC auf 127.0.0.1. Einheiten und Pfade stehen in [`testplan.json`](../testplan.json), der Aufruf in der [gemeinsamen Entwicklung](../../docs/ENTWICKLUNG.md#teststufen-und-gemeinsame-bausteine).

Für einen Lauf mit dem echten Windows-Programm im Emulator die Debug-Fassung von Kontaktkur auf dem PC starten, unter „Handy koppeln“ den Link kopieren und als Deep Link übergeben (Anführungszeichen wegen `&`):

```powershell
adb -s emulator-5554 shell "am start -a android.intent.action.VIEW -d '<Link>' de.solvex.kontaktkur"
```

### Abnahme

Vor jedem Release am signierten Release-Build abhaken, zuerst auf `Galaxy_S25_Ultra` mit erfundenen Kontakten. Das Ergebnis steht im Abschlussbericht, nicht im Repository.

- [ ] Frisch installieren, Zugriff erlauben und per QR-Code koppeln: Der PC liest alle Kontakte, Konten und Gruppen.
- [ ] Am PC bearbeiten, Dublette zusammenführen und übertragen: Die Änderungen stehen in der Kontakte-App.
- [ ] Am PC eine Gruppe anlegen, einem Kontakt zuordnen, eine andere umbenennen und eine löschen: Die Kontakte-App zeigt die Gruppen so, die Kontakte der gelöschten Gruppe bleiben.
- [ ] Am Handy einen Kontakt ändern und am PC denselben übertragen: Der PC meldet einen Konflikt, nichts wird überschrieben.
- [ ] Kontaktkur auf dem PC schließen und wieder starten: Die App wartet und verbindet sich von selbst.
- [ ] Handy neu starten: Die Verbindung kommt ohne Öffnen der App zurück.
- [ ] „Trennen“ tippen und den PC neu starten: Die App bleibt getrennt.

## Vorschau

Die echten Emulatoraufnahmen liegen in `docs/screenshots/store/`. Für die Aufnahme „Verbunden“ startet das Testwerkzeug des Windows-Programms einen Kontaktkur-Server mit dem erfundenen Namen „Arbeitszimmer-PC“ auf 127.0.0.1 und gibt den Kopplungslink für den Emulator aus:

```powershell
dotnet run --project ..\Windows-Programme\project\kontaktkur\tests\Kontaktkur.Tests -c Release -- --aufnahme-pc
```

Aufgenommen wird mit 1080 × 2400 Pixeln (`adb shell wm size 1080x2400`, Dichte 420) und dem Demo-Modus der Statusleiste; danach beides zurücksetzen. Echte Kontakte und Rechnernamen gehören nie in ein Bild.

## Version und Release

Die führende Produktversion steht in `gradle.properties` als `release.versionName`. Aktuell: `1.0` / Build `1`. Sie folgt der Version von Kontaktkur für Windows, solange beide denselben Protokollvertrag sprechen.

```powershell
python project/tools/android-release/build_signed_release.py --area kontaktkur
```

Der Release-Build verwendet die gemeinsame Solvex-Signiersicherung, R8 und Ressourcenoptimierung und bettet Store-Icon, Beschreibung, aktuellen Changelog und die Aufnahmen in die APK ein. Voraussetzungen stehen in der [Signieranleitung](../../docs/SIGNIERUNG.md).

## CI

`kontaktkur-check.yml` prüft bei jeder Änderung des Bereichs JVM-Tests, Lint sowie Debug- und Release-Build. `kontaktkur-release.yml` ruft diesen Prüfweg auf und baut, signiert und veröffentlicht einen Release nur bei manuellem Start auf dem Bereichstag `kontaktkur/v<Version>`.
