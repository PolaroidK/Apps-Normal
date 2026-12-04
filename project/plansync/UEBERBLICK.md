<p align="center">
  <img src="app/store-icon.png" alt="PlanSync-Logo" width="210">
</p>

# PlanSync
![Version 5.0](https://img.shields.io/badge/Version-5.0-7daed5) ![Android, Wear OS und Web](https://img.shields.io/badge/Plattformen-Android%20%C2%B7%20Wear%20OS%20%C2%B7%20Web-3DDC84)
[![PlanSync prüfen](https://github.com/PolaroidK/Apps-Normal/actions/workflows/plansync-check.yml/badge.svg?branch=main)](https://github.com/PolaroidK/Apps-Normal/actions/workflows/plansync-check.yml)

PlanSync hält einen Dienstplan zwischen Smartphone, Wear-OS-Uhr und Browser synchron.
PlanSync ist ein Bereich des Monorepos; der gemeinsame Einstieg ist die [README](../../README.md).

## Vorschau

<p align="center">
  <img src="docs/screenshots/store/01_dienstplan.webp" width="230" alt="Dienstplan mit Beispielschichten">
  <img src="docs/screenshots/store/03_arbeitszeit.webp" width="230" alt="Arbeitszeitauswertung mit Beispieldaten">
</p>

Die Web-App mit den erfundenen Beispielpersonen Mara und Leon:

<p align="center">
  <img src="docs/screenshots/web/01-dienstplan-desktop.jpg" width="900" alt="PlanSync Web in heller Desktopansicht: Monat mit sechs Wochen und den Beispielpersonen Mara und Leon">
</p>
<p align="center">
  <img src="docs/screenshots/web/02-dienstplan-dunkel.jpg" width="600" alt="PlanSync Web im Dunkelmodus mit getrennten Personenzeilen und farbigen Schichtarten">
  <img src="docs/screenshots/web/03-dienstplan-mobil.jpg" width="230" alt="Kompakte mobile Web-Ansicht mit Kennzahlen und Dienstplan für Mara und Leon">
</p>

## Beschreibung

PlanSync hält deinen Dienstplan zwischen Android-Smartphone, Wear-OS-Uhr und
Browser synchron. Du kannst Schichten planen, deinen Plan mit einer zweiten
Person vergleichen und Arbeitszeit sowie Urlaub im Blick behalten.

Tages-, Wochen- und Monatsansicht zeigen deine Dienste übersichtlich. Für eigene
Unternehmen kannst du Firmenlogo und Arbeitszeitmodell pflegen; Monats- und
Jahresauswertungen lassen sich als PDF exportieren. Die Uhr zeigt deinen Plan
auch als Tile und Komplikation und kann den zuletzt gespeicherten Stand offline
anzeigen. Über ein Konto greifst du auf denselben Dienstplan auf Smartphone und
im Browser zu; die Uhr wird mit einem zeitlich begrenzten Code gekoppelt.

- Tages-, Wochen- und Monatsansicht mit frei wählbaren Schichtarten und Firmen.
- Gemeinsamer Planvergleich, Synchronisierung und Anzeige des nächsten gemeinsam
  freien Tages.
- Arbeitszeit- und Urlaubsauswertung mit PDF-Export.
- Wear-OS-App mit synchronisiertem Plan, Tile, Komplikation und Benachrichtigungen.
- Browser-App mit festen Personenzeilen, Hell-/Dunkeldarstellung, Profil und PDF-Auswertungen.

## Voraussetzungen und Installation

Die Produktversion ist **5.0 / Build 43** für Smartphone und Uhr:

- [PlanSync 5.0 für Android-Smartphones](https://github.com/PolaroidK/Apps-Normal/releases/download/plansync/v5.0/PlanSync_5.0_APP.apk)
- [PlanSync 5.0 für Wear OS](https://github.com/PolaroidK/Apps-Normal/releases/download/plansync/v5.0/PlanSync_5.0_WATCH.apk)
- [PlanSync im Browser](https://plansync-2b78f.web.app/)

1. Lade die Smartphone-APK auf ein Gerät mit Android 15 (API 35) oder neuer.
2. Öffne die Datei und bestätige die Installation. Android kann die Erlaubnis zum Installieren aus dieser Quelle anfordern.
3. Für die Uhr (API 35 oder neuer) Entwickleroptionen und drahtloses Debugging
   aktivieren, mit den Android Platform Tools koppeln und nur die Watch-APK
   installieren; danach das drahtlose Debugging wieder ausschalten:

   ```text
   adb pair <IP:Kopplungsport>
   adb connect <IP:Debuggingport>
   adb install -r --user 0 PlanSync_5.0_WATCH.apk
   ```

Beide APKs verwenden dieselbe Paketkennung; installiere die passende Fassung auf
dem jeweiligen Gerät. Die Web-App läuft in aktuellen Desktop- und Mobilbrowsern.

## Erste Schritte

Melde dich an oder registriere ein Konto und ergänze im Profil dein Unternehmen
sowie deine Arbeitszeit. Danach kannst du im Kalender eine Schicht planen. Unter
**Gemeinsam** vergleichst du deinen Plan nach einer Partner-Verknüpfung mit dem
einer zweiten Person. Die Uhr koppelst du mit einem Wear-Code, den du in der
Smartphone- oder Web-App erstellst und in den Einstellungen der Uhr einlöst; sie
synchronisiert danach direkt mit deinem Konto.

## Konfiguration und Daten

Profil und Dienstpläne liegen in Firebase im Projekt `plansync-2b78f`; wer was
lesen und schreiben darf, regeln die Firestore-Regeln. Sammlungen, Felder und
Schichtarten beschreibt [DATENFORMAT](docs/DATENFORMAT.md). Zugangsdaten und
lokale Konfiguration gehören nicht in Git.

## Entwicklung

Einrichtung, Bauen, Prüfen und signierter Release stehen in
[ENTWICKLUNG](docs/ENTWICKLUNG.md). Weitere Unterlagen:

- [Architektur und Entscheidungen](docs/ARCHITEKTUR.md)
- [Design](docs/DESIGN.md) und [Web-App](docs/WEB.md)
- [Vorschau aufnehmen](docs/VORSCHAU.md)
- [Signieranleitung](../docs/SIGNIERUNG.md)
- [Änderungen je Version](CHANGELOG.md)

## Hilfe und Mitwirken

Fehler und Verbesserungsvorschläge können dem Verantwortlichen mit
Produktversion, Gerät und nachvollziehbaren Schritten gemeldet werden, ohne
Kontodaten oder private Inhalte; Hinweise zu Sicherheitslücken stehen in
[SECURITY](../../SECURITY.md). Vor Beiträgen die
[Agentenregeln](../../agent-rules.json) lesen und die Prüfungen für die
betroffenen Komponenten ausführen.

## Lizenz und Verantwortliche

Verantwortlich: [PolaroidK](https://github.com/PolaroidK). Eine eigene
Projektlizenz ist nicht hinterlegt; daraus folgt keine Erlaubnis zur
Weiterverwendung oder Weiterverteilung.
