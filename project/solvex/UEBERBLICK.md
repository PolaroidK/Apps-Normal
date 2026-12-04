<p align="center">
  <img src="app/store-icon.png" alt="Solvex App-Store-Symbol" width="180">
</p>

# Solvex
![Version 2.7](https://img.shields.io/badge/Version-2.7-3DDC84) ![Android & Wear OS](https://img.shields.io/badge/Platform-Android%20%26%20Wear%20OS-3DDC84?logo=android&logoColor=white)
[![Solvex prüfen](https://github.com/PolaroidK/Apps-Normal/actions/workflows/solvex-check.yml/badge.svg?branch=main)](https://github.com/PolaroidK/Apps-Normal/actions/workflows/solvex-check.yml)

Solvex ist ein eigener App-Store für Android und Wear OS mit Verwaltung im Browser.
Solvex ist ein Bereich des Monorepos; der gemeinsame Einstieg ist die [README](../../README.md).

## Vorschau

<p align="center">
  <img src="docs/screenshots/store/01_uebersicht.webp" width="230" alt="App-Katalog mit Beispieldaten">
  <img src="docs/screenshots/store/04_updates.webp" width="230" alt="Updateübersicht mit erfundenen Einträgen">
</p>

Der Windows-Katalog im Web-Dashboard mit erfundenen Daten:

<p align="center">
  <img src="docs/screenshots/web/windows-katalog.webp" width="760" alt="Windows-Katalog mit erfundenem Programm, Kategorie, Version und Bereich Werkstatt">
</p>

## Beschreibung

Solvex ist ein App-Store mit Publisher-Verwaltung für Android und Wear OS. Nutzer sehen freigegebene Apps, erhalten Updates und installieren sie; Publisher verwalten Apps, Versionen und Freigaben über ein Web-Dashboard.

Bei verbundener Wear-OS-Uhr zeigt der Bereich **Uhr-Apps** die freigegebenen Katalogeinträge mit Watch-APK. Die Solvex-Begleitapp steht separat als Watch-APK bereit. In der Handy-App können Administratoren neuen Konten einen optionalen internen Namen geben.

- Freigegebene Apps suchen, ansehen und installieren.
- Android-Apps aktualisieren und über neue Versionen benachrichtigt werden.
- Installationsstatus von Smartphone und gekoppelter Wear-OS-Uhr verfolgen.
- Beschreibungen, Screenshots und Changelogs am App-Eintrag ansehen.
- Apps, Nutzer, Bereiche, Bewertungen, Einladungen und Wartungsmodus im Web-Dashboard verwalten.
- Windows-Anwendungen für freigeschaltete Windows-Bereiche im Browser anbieten.

## Voraussetzungen und Installation

Die Produktversion ist **2.7 / Build 33** für Smartphone- und Watch-App. Der
signierte Release enthält die
[Smartphone-APK](https://github.com/PolaroidK/Apps-Normal/releases/download/solvex/v2.7/Solvex_2.7_APP.apk)
und die [Watch-APK](https://github.com/PolaroidK/Apps-Normal/releases/download/solvex/v2.7/Solvex_2.7_WATCH.apk).

1. Lade die Smartphone-APK auf dein Android-Gerät.
2. Öffne die Datei und bestätige die Installation. Android kann die Erlaubnis zum Installieren aus dieser Quelle anfordern.
3. Installiere bei Bedarf die Watch-APK auf der gekoppelten Uhr.

Beide Apps benötigen Android 15 beziehungsweise Wear OS mit API 35 oder neuer.
Das Web-Dashboard läuft unter https://solvex-store.web.app in aktuellen Desktop-
und Mobilbrowsern.

## Erste Schritte

Melde dich mit deinem Solvex-Konto an. Unter **Entdecken** findest du freigegebene
Apps, **Meine Apps** zeigt installierte Anwendungen und **Updates** verfügbare
Aktualisierungen. Neue Konten entstehen über eine Einladung per E-Mail oder
werden von Administratoren angelegt.
Administratoren pflegen Katalog, Nutzer und Bereiche im Web-Dashboard.

## Konfiguration und Daten

Katalog, Konten, Bewertungen und Dateien liegen in Firebase; wer was sieht,
regeln Bereiche und die Firebase-Sicherheitsregeln. Datenmodell, Bereitstellung
und Einladungen beschreibt [BETRIEB](docs/BETRIEB.md), den Windows-Katalog
[WINDOWS](docs/WINDOWS.md), die Datenschutzhinweise der App
[DATENSCHUTZ](docs/DATENSCHUTZ.md). Zugangsdaten und lokale Konfiguration
gehören nicht in Git.

## Entwicklung

Einrichtung, Bauen, Prüfen und signierter Release stehen in
[ENTWICKLUNG](docs/ENTWICKLUNG.md). Weitere Unterlagen:

- [Architektur und Entscheidungen](docs/ARCHITEKTUR.md)
- [Handy-Updates](docs/UPDATES.md) und [Wartungsmodus](docs/WARTUNGSMODUS.md)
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
