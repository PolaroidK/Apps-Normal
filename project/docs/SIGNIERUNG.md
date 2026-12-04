# Signierung und Release-Ablage der Android-Apps

Alle Android-Apps des Repositorys (Bella Cucina, InstaSave, PlanSync, Solvex) verwenden dieselbe
Solvex-Signieridentität. Erwarteter Zertifikat-Fingerabdruck (SHA-256), versioniert in
`project/tools/android-release/certificate.sha256`:

`3b4a029b8aec50d3a35e12c80a85f7672d14c82edda374f4f72a7af9d53b2907`

Die gemeinsamen Werkzeuge liegen in `project/tools/android-release/`. Jeder Bereich liefert nur seine
Angaben in `project/<bereich>/signing/release.json`:

| Feld | Bedeutung |
| --- | --- |
| `produkt` | Produktname, zugleich Ordner unter `<Dokumente>/Releases/Android/` |
| `paket` | erwartete Paketkennung aller APKs des Bereichs |
| `gradleTasks` | Standard-Tasks des lokalen signierten Builds |
| `apks` | je APK `art` (Ablageordner `App` oder `Watch`), Gradle-`modul`, Release-Dateiname `datei` und optional Pflicht-`assets` |
| `r8Diagnosen` | optional; sichert R8-Mapping und Diagnosen privat (derzeit InstaSave) |

## Verschlüsselte Sicherung

Dauerhaft benötigt werden die verschlüsselte Sicherung
`.local/signing/solvex-release-backup.tar.gpg` und ihr Archivpasswort. `.local/` ist Git-ignoriert; die
Sicherung wird nicht versioniert und muss in einem frischen Klon aus einer geschützten Quelle
(Passwortmanager oder private Ablage) dorthin gelegt werden. Das AES-256/GnuPG-Archiv enthält `solvex-release`, `signing.json` mit Alias und
Signierpasswörtern sowie `WIEDERHERSTELLUNG.txt`. Sie gehört in keine APK und kein Release-Asset.

## Lokal signiert bauen

Benötigt werden Python 3.11 oder neuer, GnuPG, das passende JDK und das Android SDK. Git für Windows
enthält GnuPG; das Skript findet diese Installation automatisch. Aus dem Repository-Stamm:

```powershell
python project/tools/android-release/build_signed_release.py --area <bereich>
```

Das Passwort wird verdeckt abgefragt. Das Skript entschlüsselt in ein privates temporäres Verzeichnis,
prüft Schlüsselbytes, Zertifikat und eine echte Signierprobe und startet dann die Gradle-Tasks aus
`release.json`. Die ignorierte `.local/<bereich>/keystore.properties` existiert nur während des Aufrufs;
eine bereits vorhandene wird nicht überschrieben. Schlüssel und Konfiguration werden auch nach Fehlern
entfernt; kurzlebige Klartextgeheimnisse kommen nicht in den Papierkorb.

Danach prüft das Skript jede APK unter `build/<bereich>/<modul>/outputs/apk/release/`: Signatur gegen
den Fingerabdruck, Paketkennung, Version und Build aus `gradle.properties`, Pflicht-Assets und das
Fehlen von Signiermaterial. Debug-Builds laufen direkt über den Gradle Wrapper und brauchen kein
Archivpasswort.

| Option | Wirkung |
| --- | --- |
| `--verify-only` | nur Sicherung, Zertifikat und Signierprobe prüfen, ohne App-Build |
| `--password-env NAME` | Passwort aus einer geschützten Umgebungsvariablen lesen; nie das Passwort selbst als Argument |
| `--tasks …` | andere Gradle-Tasks statt der Standardauswahl |
| `--export-dir <wurzel>` | nach dem Build den veröffentlichten GitHub-Release mit `Get-SignedRelease.ps1` ablegen |

Mit `r8Diagnosen` sichert das Skript zu jeder APK das R8-Mapping unter
`~/.android/release-diagnostics/<paket>/<APK-SHA-256>/`. Unter Windows erhält dieser Ordner eine private
ACL für den Benutzer und SYSTEM; `build.json` verbindet APK-Digest, Quellfingerabdruck, Basiscommit und
lokale Änderungen.

## Gradle-Einbindung

Jedes App-Modul bindet `project/gradle/android-release.gradle` ein. Die Datei prüft das
Versionsschema `<major>.<minor>` mit genau einer Stelle hinter dem Punkt und signiert den
Release-Build, wenn `.local/<bereich>/keystore.properties` vorliegt:

```properties
storeFile=<absoluter Pfad zum entschlüsselten Keystore>
storePassword=<Wert>
keyAlias=<Wert>
keyPassword=<Wert>
```

Die Datei legen nur `build_signed_release.py` und die Release-Workflows an und entfernen sie wieder.
Ohne sie entsteht eine unsignierte Release-APK, etwa für eine R8-Prüfung; Debug-Builds verwenden den
lokalen Debug-Schlüssel. Ersatzschlüssel gibt es nicht.

## Veröffentlichten Release ablegen

```powershell
pwsh -NoProfile -File project/tools/android-release/Get-SignedRelease.ps1 -Area <bereich>
```

Die Hilfe startet keinen Workflow und veröffentlicht nichts. Sie lädt die APKs des Releases
`<bereich>/v<Version>`, prüft GitHub-Prüfsumme, Signatur, Paketkennung und Version und legt sie erst
danach unter `<Dokumente>/Releases/Android/<produkt>/App/` beziehungsweise `Watch/` ab. Abweichende
vorhandene Zieldateien werden nicht überschrieben. `-DestinationRoot` wählt ein anderes eigenes Ziel,
`-WhatIf` zeigt nur das Vorhaben. Liegen alle APKs schon in der Ablage, endet die Hilfe ohne Download.
Das Android-SDK wird über `ANDROID_HOME`, `ANDROID_SDK_ROOT` oder den Standardort von Android Studio
gefunden.

Alle Bereiche auf einmal, unabhängig vom eigenen Arbeitsstand, und auf Wunsch bei jeder Anmeldung:

```powershell
pwsh -NoProfile -File project/tools/release-ablage/Sync-ReleaseAblage.ps1            # sofort
pwsh -NoProfile -File project/tools/release-ablage/Sync-ReleaseAblage.ps1 -Register  # Windows-Aufgabe
```

Voraussetzungen sind Windows, GitHub CLI mit Zugriff, Android Build Tools und ein sauberer lokaler
Stand, der dem GitHub-Standardbranch entspricht. Der Bereichstag muss lokal und auf GitHub auf
denselben Commit zeigen, und der Bereich darf sich seitdem nicht geändert haben. Ausgenommen sind
`UEBERBLICK.md` und `docs/`; die in die APK eingebettete Produktbeschreibung (`## Beschreibung` in
`UEBERBLICK.md`) muss aber unverändert sein.

## GitHub

| Secret | Inhalt |
| --- | --- |
| `ANDROID_SIGNING_BACKUP_BASE64` | Base64 der verschlüsselten Sicherung; Quelle der Signierung in den Release-Wegen |
| `ANDROID_SIGNING_BACKUP_PASSWORD` | Archivpasswort der Sicherung |

Base64 schützt keine Geheimnisse; diese Werte gehören ausschließlich in geschützte Secrets. Eigene Forks
benötigen eigene Secrets und Veröffentlichungsrechte.

- `<bereich>-release.yml` baut und signiert einen Bereich mit `build_signed_release.py` aus der
  Sicherung, genau wie lokal, prüft die Signatur gegen `certificate.sha256` und veröffentlicht nur
  mit `publish=true`. Die Sicherung liegt dabei nur kurzlebig in einer geschützten temporären Datei.
- Der Abnahmelauf eines Release-Wegs (`publish=false`) ist zugleich die Prüfung der Sicherung in der CI:
  Er entschlüsselt sie, signiert und gleicht das Zertifikat ab, ohne Werte auszugeben.
- `repository-check.yml` prüft die gemeinsamen Werkzeuge bei jedem Push mit synthetischen Daten:
  Passwort- und Secretweg sowie die sichere Ablage.
