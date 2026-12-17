<p align="center"><img src="app/store-icon.png" width="112" alt="Kontaktkur-Logo"></p>

# Kontaktkur

**Die Wäsche für dein Adressbuch.** Die Kontaktkur-App verbindet dein Android-Handy im WLAN mit Kontaktkur auf dem PC. Dort räumst du deine Kontakte in Ruhe auf; die App liefert sie und speichert die Änderungen sicher zurück.

![Android 15+](https://img.shields.io/badge/Android-15%2B-3DDC84?logo=android&logoColor=white)
![Version 1.0 · Build 1](https://img.shields.io/badge/Version-1.0%20%C2%B7%20Build%201-5949D7)
[![Kontaktkur prüfen](https://github.com/PolaroidK/Apps-Normal/actions/workflows/kontaktkur-check.yml/badge.svg?branch=main)](https://github.com/PolaroidK/Apps-Normal/actions/workflows/kontaktkur-check.yml)

Kontaktkur ist ein Bereich des Monorepos; der gemeinsame Einstieg ist die [README](../../README.md). Das Gegenstück für Windows liegt im Repository Windows-Programme unter `project/kontaktkur`.

## Vorschau

<p align="center">
  <a href="docs/screenshots/store/01_start.webp"><img src="docs/screenshots/store/01_start.webp" width="240" alt="Startseite vor dem Koppeln"></a>
  <a href="docs/screenshots/store/02_verbunden.webp"><img src="docs/screenshots/store/02_verbunden.webp" width="240" alt="Mit einem PC verbunden"></a>
</p>

Echte App-Aufnahmen aus dem Emulator mit einem erfundenen PC-Namen.

## Beschreibung

Doppelte Einträge, Kontakte verstreut über Google, Gerät und Samsung-Konto, Nummern mal mit 0, mal mit +49: Kontaktkur bringt Ordnung in dein Adressbuch. Die App ist die Brücke zwischen deinem Handy und Kontaktkur auf dem PC. Gearbeitet wird bequem am großen Bildschirm.

Du koppelst die App einmal per QR-Code mit dem PC. Danach liest Kontaktkur auf dem PC alle deine Kontakte. Dort führst du Dubletten zusammen, ziehst alles in ein Konto wie Google um und bearbeitest, was nicht stimmt. Bevor etwas aufs Handy zurückgeht, zeigt der PC jede Änderung und legt eine Sicherung an. Die App speichert die Änderungen paketweise ganz oder gar nicht und überschreibt nichts, was du inzwischen auf dem Handy geändert hast.

Deine Kontakte gehen verschlüsselt und nur an deinen gekoppelten PC im selben WLAN, nie ins Internet. Einträge von Apps wie WhatsApp bleiben unberührt.

## Voraussetzungen und Installation

Android 15 oder neuer und Kontaktkur 1.0 für Windows auf einem PC im selben WLAN. Für das Scannen des QR-Codes nutzt die App den Codescanner der Google-Play-Dienste; eine Kameraberechtigung braucht sie dafür nicht. Installiert wird die App aus dem Solvex Appstore oder als APK aus dem GitHub-Release.

## Erste Schritte

1. Die App öffnen und **Zugriff erlauben**: Kontakte, lokales Netz und Benachrichtigungen.
2. Auf dem PC in Kontaktkur **Handy koppeln** wählen, in der App **Mit PC koppeln** tippen und den QR-Code scannen.
3. Sobald „Verbunden“ erscheint, am PC weiterarbeiten. Die App kann im Hintergrund bleiben; eine Benachrichtigung zeigt die Verbindung.

Die App hält die Verbindung dauerhaft wie Smartphone Link: Ist der PC aus oder das WLAN weg, wartet sie und verbindet sich von selbst wieder, auch nach einem Neustart des Handys. Nur **Trennen** beendet das, bis du wieder **Verbinden** tippst.

## Konfiguration und Daten

Die App speichert nur die Kopplung: Name und Adressen des PCs, den Fingerabdruck seines Zertifikats und ein Gerätetoken. Sie liegt im privaten Speicher der App und ist von Android-Sicherung und Geräteumzug ausgenommen. **Kopplung entfernen** löscht sie. Kontakte speichert die App nicht zusätzlich; Sicherungen legt Kontaktkur auf dem PC an.

Gelöschte Kontakte in synchronisierten Konten wie Google oder dem Samsung-Konto entfernt die nächste Synchronisierung des Handys auch dort. Kontakte, die nur in WhatsApp gespeichert sind, liegen nicht im Adressbuch des Handys und erscheinen deshalb nicht.

## Entwicklung

Gradle-Projekt mit dem Modul `app/` (Kotlin, Jetpack Compose) und dem Protokollvertrag `contracts/protokoll.json`, bytegleich mit der führenden Fassung in Windows-Programme. Bauen, Prüfen, Emulatorlauf und Release beschreibt die [Entwicklungsanleitung](docs/ENTWICKLUNG.md).

## Hilfe und Mitwirken

Findet die App den PC nicht: Läuft Kontaktkur auf dem PC, sind beide Geräte im selben WLAN, und ist das Netz in Windows als privat eingestuft? Meldungen und Vorschläge an den Maintainer, bitte ohne echte Kontaktdaten.

## Lizenz und Verantwortliche

Maintainer: [PolaroidK](https://github.com/PolaroidK). Für den eigenen Quellcode ist keine Lizenzfreigabe hinterlegt. Fremde Bestandteile nennen die [Drittanbieterhinweise](THIRD_PARTY_NOTICES.md).
