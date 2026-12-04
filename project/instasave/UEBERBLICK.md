<p align="center"><img src="assets/branding/readme-header.svg" width="1000" alt="InstaSave – Zum Behalten schön. Reels, Videos und Fotos."></p>

# InstaSave

Deine Lieblingsmomente zum Mitnehmen. InstaSave speichert öffentliche Instagram-Reels, Videos und Fotos sowie Facebook-Reels auf deinem Android-Gerät – mit einer ruhigen Oberfläche in Pflaume und Rosa und der geschwungenen Schrift Grand Hotel.

![Android 15+](https://img.shields.io/badge/Android-15%2B-3DDC84?logo=android&logoColor=white)
![Version 1.1 · Build 2](https://img.shields.io/badge/Version-1.1%20%C2%B7%20Build%201-f2457f)
[![InstaSave prüfen](https://github.com/PolaroidK/Apps-Normal/actions/workflows/instasave-check.yml/badge.svg?branch=main)](https://github.com/PolaroidK/Apps-Normal/actions/workflows/instasave-check.yml)

InstaSave ist ein Bereich des Monorepos; der gemeinsame Einstieg ist die [README](../../README.md).

## Vorschau

<p align="center">
  <a href="docs/screenshots/store/01_start.webp"><img src="docs/screenshots/store/01_start.webp" width="300" alt="Startseite mit Grand Hotel und Link-Eingabe"></a>
  <a href="docs/screenshots/store/02_downloads.webp"><img src="docs/screenshots/store/02_downloads.webp" width="300" alt="Mediengalerie mit künstlichen Beispielmedien"></a>
</p>
<p align="center">
  <a href="docs/screenshots/store/03_player.webp"><img src="docs/screenshots/store/03_player.webp" width="300" alt="Integrierter Videoplayer mit Pause und Zeitleiste"></a>
  <a href="docs/screenshots/store/04_foto.webp"><img src="docs/screenshots/store/04_foto.webp" width="300" alt="Formatgerechte Fotoansicht mit Teilen und Öffnen"></a>
</p>

Echte App-Aufnahmen aus einem isolierten Android-Emulator; alle dargestellten Medien sind künstlich erzeugt.

## Beschreibung

InstaSave bewahrt öffentliche Instagram-Reels, Videos und Fotos sowie Facebook-Reels auf deinem Android-Gerät. Kopiere einen passenden Link oder teile ihn direkt mit InstaSave. Mit wenigen Schritten wird daraus eine lokale Datei, die du jederzeit wieder ansehen kannst.

Die Oberfläche konzentriert sich auf Startseite und Downloads. In der Mediengalerie erkennst du deine Dateien an Vorschaubildern, verständlichen Titeln und Angaben zu Datum und Größe. Videos öffnest du im integrierten Player mit Pause und Zeitleiste; Fotos werden vollständig im passenden Format angezeigt. Gespeicherte Medien kannst du teilen, in einer anderen App öffnen oder nach Rückfrage entfernen.

Grand Hotel, ruhige Pflaumentöne und dezente rosa Akzente geben InstaSave seinen eigenen Charakter. Die App enthält keine Werbung, Käufe oder Registrierung. Bereits gespeicherte Dateien bleiben auch offline verfügbar. Für neue Downloads ist Internet nötig; private Inhalte und Medien mit erforderlicher Anmeldung werden nicht unterstützt. Die Verfügbarkeit öffentlicher Inhalte hängt von den jeweiligen Diensten ab.

## Voraussetzungen und Installation

Benötigt wird Android 15 (API 35) oder neuer. Lade die [signierte APK](https://github.com/PolaroidK/Apps-Normal/releases/download/instasave/v1.1/InstaSave-1.1.apk) herunter, installiere sie und erlaube bei Bedarf die Installation aus der verwendeten Quelle.

## Erste Schritte

Kopiere einen öffentlichen Beitrags- oder Reel-Link in Instagram oder einen öffentlichen Reel-Link in Facebook. Tippe in InstaSave auf **Einfügen** und **Herunterladen**. In **Downloads** öffnest du eine Kachel durch Antippen. Videos spielen in der integrierten Medienansicht; Fotos werden vollständig angezeigt. Über das Kreuz oder die Zurück-Taste gelangst du wieder zur Galerie. Das Pfeilsymbol öffnet eine Datei in einer anderen App.

## Konfiguration und Daten

Dateien liegen im öffentlichen Geräteordner `Download/InstaSave`. **Entfernen** löscht die Datei nach Rückfrage. Dateien bleiben bei einer Deinstallation grundsätzlich im öffentlichen Download-Ordner; der interne Verlauf wird entfernt.

Die Suche benötigt Internet und nutzt für Instagram `saveinsta.to` sowie Instagram-Endpunkte. Facebook-Reels werden direkt über öffentliche Facebook-Seitendaten aufgelöst. Dabei wird der eingefügte Link an den jeweiligen Dienst übertragen; die Medien werden von Instagram-/Facebook-CDNs geladen. Private Inhalte und Inhalte mit erforderlicher Anmeldung werden nicht unterstützt. Externe Dienste können ihre Schnittstellen ändern oder Anfragen begrenzen. Bereits gespeicherte Dateien lassen sich offline ansehen und teilen.

## Entwicklung

Voraussetzungen, Bauen, Prüfen und signierter Release stehen in
[ENTWICKLUNG](docs/ENTWICKLUNG.md), Store-Inhalte und Emulator-Aufnahmen in
[VORSCHAU](docs/VORSCHAU.md), der gemeinsame Signierweg in der
[Signieranleitung](../docs/SIGNIERUNG.md). Änderungen je Version stehen im
[Changelog](CHANGELOG.md).

## Hilfe und Mitwirken

Fehler mit Produktversion, Android-Version und nachvollziehbaren Schritten melden; persönliche Links und Inhalte dabei weglassen. Für Beiträge gelten die [Projektregeln](../../agent-rules.json).

## Lizenz und Verantwortliche

Verantwortlich: [PolaroidK](https://github.com/PolaroidK). Für den eigenen App-Code wurde noch keine öffentliche Lizenz festgelegt. Mitgelieferte Fremdbestandteile und ihre Lizenzen nennt [THIRD_PARTY_NOTICES](THIRD_PARTY_NOTICES.md).

InstaSave ist kein Produkt von Instagram, Facebook oder Meta. Lade nur Inhalte herunter, für die du die nötigen Rechte hast.
