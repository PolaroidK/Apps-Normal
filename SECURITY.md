# Sicherheitsrichtlinie

## Geltung

Diese Richtlinie gilt für alle Produkte dieses Repositorys mit eigenem Backend
oder Nutzerkonten:

- **Bella Cucina:** Android-App, Web-App, Import-Endpunkt (Cloudflare Worker)
  und Firebase-Projekt `rezeptapp-37253`.
- **Solvex:** Handy- und Wear-OS-App, Web-Dashboard und Firebase-Projekt
  `solvex-ba8d1`.
- **PlanSync:** Smartphone- und Wear-OS-App, Web-App und Firebase-Projekt
  `plansync-2b78f`.

InstaSave betreibt weder Backend noch Konten und fällt nicht darunter.

Sicherheitskorrekturen werden für den aktuellen Stand des `main`-Branches
bewertet. Ältere APKs, lokale Builds und nicht mehr veröffentlichte Versionen
erhalten keine zugesicherte Unterstützung.

## Schwachstellen melden

Bitte Sicherheitslücken nicht in einem öffentlichen Issue offenlegen. Melde sie
für jedes Produkt privat an den Verantwortlichen
[PolaroidK](https://github.com/PolaroidK) und beschreibe:

- betroffenes Produkt, Komponente und Version,
- reproduzierbare Schritte,
- mögliche Auswirkungen,
- bekannte Umgehungen oder einen Fix-Vorschlag.

Zugangsdaten, Tokens, Keystores, vollständige Nutzerdaten oder produktive
Firebase-Exporte dürfen nicht an einen Bericht angehängt werden.

## Geheimnisse

Lokale Android-, Firebase- und Worker-Konfiguration bleibt in ignorierten
Dateien. GitHub Actions erhält notwendige Werte ausschließlich über
Repository-Secrets. Ein versehentlich veröffentlichter Schlüssel gilt als
kompromittiert und muss zuerst widerrufen oder rotiert werden, bevor die
Git-Historie bereinigt wird.
