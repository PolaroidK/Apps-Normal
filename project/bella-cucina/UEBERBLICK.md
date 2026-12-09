<p align="center">
  <img src="app/store-icon.png" alt="Bella Cucina" width="200">
</p>

# Bella Cucina
![Version 1.1](https://img.shields.io/badge/Version-1.1-3DDC84) ![Android & Web](https://img.shields.io/badge/Platform-Android%20%26%20Web-3DDC84?logo=android&logoColor=white)
[![Bella Cucina prüfen](https://github.com/PolaroidK/Apps-Normal/actions/workflows/bella-cucina-check.yml/badge.svg?branch=main)](https://github.com/PolaroidK/Apps-Normal/actions/workflows/bella-cucina-check.yml)

Bella Cucina sammelt Familienrezepte, Kochbuchfotos und Rezepte aus dem Web an einem Ort.
Android-App und WebApp helfen beim Finden, Anpassen und Schritt-für-Schritt-Kochen.
Bella Cucina ist ein Bereich des Monorepos; der gemeinsame Einstieg ist die [README](../../README.md).

## Vorschau

<p align="center">
  <img src="docs/screenshots/store/01_rezeptauswahl.webp" width="230" alt="Rezeptübersicht mit Beispielrezepten">
  <img src="docs/screenshots/store/04_rezeptkarte.webp" width="230" alt="Rezeptkarte mit synthetischen Zutaten">
</p>

Die WebApp mit synthetischen Beispielrezepten, auch offline:

<p align="center"><img src="docs/screenshots/web/web-preview.png" alt="WebApp mit lokaler Rezeptsammlung" width="640"></p>

## Beschreibung

Importiere Rezepte aus einem Foto oder einer Webadresse, prüfe die erkannte
Zutatenliste und speichere sie in deiner Sammlung. Rezepte und Bilder bleiben
auch offline verfügbar.

Der Android-Küchentimer läuft auch bei gesperrtem Bildschirm weiter. Die
Systemanzeige zeigt die Restzeit und lässt sich dort stoppen. Auf unterstützten
Geräten erscheint sie als kompakte Live-Anzeige; „Timer öffnen“ führt nach dem
Entsperren direkt zur Timeransicht. Beim ersten Start des Timers benötigt die App
die Freigaben für Benachrichtigungen und genaue Alarme.

- Rezepte aus Fotos und Webadressen übernehmen und vor dem Speichern prüfen.
- Schritt für Schritt kochen und Portionsmengen anpassen.
- Kategorien, Suche, Favoriten und Zufallsauswahl nutzen.
- Rezepte und Bilder offline nachschlagen und Änderungen synchronisieren.
- Zutaten an die gekoppelte Korbi-App übergeben.

## Voraussetzungen und Installation

Die Produktversion ist **1.1 / Build 2**. Die signierte [APK herunterladen](https://github.com/PolaroidK/Apps-Normal/releases/download/bella-cucina/v1.1/Bella.Cucina_1.1_APP.apk).

1. Lade die APK auf dein Android-Gerät.
2. Öffne die Datei und bestätige die Installation. Android kann die Erlaubnis zum Installieren aus dieser Quelle anfordern.
3. Starte Bella Cucina und öffne die Rezeptübersicht.

Die App benötigt Android 15 (API 35) oder neuer. Für den ersten Abruf und die
Synchronisierung ist eine Internetverbindung nötig; gespeicherte Rezepte lassen
sich anschließend offline ansehen.

Die WebApp läuft im Browser unter https://rezeptapp-37253.web.app; Aufbau und
Import-Endpunkt beschreibt [WEB](docs/WEB.md).

## Konfiguration und Daten

Rezepte, Favoriten und Bilder liegen in Firebase; wer was lesen und ändern darf,
regeln die [Firebase-Sicherheitsregeln](docs/FIREBASE.md). Das gemeinsame
Datenformat steht in [DATENFORMAT](docs/DATENFORMAT.md), die Schnittstelle zu Korbi in
[KORBI-UEBERGABE](docs/KORBI-UEBERGABE.md). Zugangsdaten und persönliche
Konfigurationen gehören nicht in Git.

## Entwicklung

Einrichtung, Bauen, Prüfen und signierter Release stehen in
[ENTWICKLUNG](docs/ENTWICKLUNG.md). Weitere Unterlagen:

- [Architektur und Entscheidungen](docs/ARCHITEKTUR.md)
- [Designsystem](docs/DESIGN.md)
- [Abhängigkeiten](docs/ABHAENGIGKEITEN.md)
- [Rezeptimport-Werkzeug](docs/WERKZEUGE.md)
- [Vorschau aufnehmen](docs/VORSCHAU.md)
- [Signieranleitung](../docs/SIGNIERUNG.md)
- [Änderungen je Version](CHANGELOG.md)

## Hilfe und Mitwirken

Fehler und Verbesserungsvorschläge können dem Verantwortlichen mit
Produktversion, Schritten und ohne persönliche Daten gemeldet werden; Hinweise zu
Sicherheitslücken stehen in [SECURITY](../../SECURITY.md). Vor Beiträgen die
[Agentenregeln](../../agent-rules.json) lesen und die Prüfungen für die
betroffenen Komponenten ausführen. Pull Requests beschreiben Zweck und
Testnachweis.

## Lizenz und Verantwortliche

Verantwortlich: [PolaroidK](https://github.com/PolaroidK). Eine eigene
Projektlizenz ist derzeit nicht hinterlegt; mitgelieferte Fremdbestandteile und
ihre Lizenzen nennt [THIRD_PARTY_NOTICES](THIRD_PARTY_NOTICES.md).
