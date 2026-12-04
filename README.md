<p align="center"><img src="project/assets/header.png" alt="Apps-Normal – Bella Cucina, InstaSave, Solvex und PlanSync"></p>

# Apps-Normal

Vier Anwendungen für Menschen, die Rezepte verwalten, öffentliche Medien speichern, freigegebene Apps installieren oder Dienstpläne synchronisieren möchten. Bella Cucina verbindet Android und Web, InstaSave arbeitet auf Android, Solvex verbindet Android, Wear OS und ein Verwaltungs-Dashboard, PlanSync Android, Wear OS und Browser. Die Produkte werden unabhängig voneinander versioniert und veröffentlicht.

![Bella Cucina 1.1](https://img.shields.io/badge/Bella_Cucina-1.1-3DDC84) ![InstaSave 1.1](https://img.shields.io/badge/InstaSave-1.1-f2457f) ![Solvex 2.7](https://img.shields.io/badge/Solvex-2.7-3DDC84) ![PlanSync 5.0](https://img.shields.io/badge/PlanSync-5.0-7daed5)

## Produkte

Die Badges zeigen die zuletzt veröffentlichte Version je Produkt. Alle Apps sind mit derselben Solvex-Identität signiert und benötigen Android 15 (API 35) oder neuer. Die Releases liegen im privaten GitHub-Repository und sind nur mit Zugriff darauf erreichbar.

### Bella Cucina

![Bella Cucina: Rezeptauswahl mit Beispieldaten](project/bella-cucina/docs/screenshots/store/01_rezeptauswahl.webp)

Bella Cucina hilft beim Sammeln, Durchsuchen und Kochen von Rezepten. Die App bietet Suche, Favoriten, Portionsanpassung und einen Küchentimer; Weboberfläche und Android-App nutzen dasselbe Firebase-Projekt. Rezepte können aus Fotos und Webadressen übernommen und vor dem Speichern geprüft werden. Für Synchronisierung und den ersten Abruf wird Internet benötigt.

**Version 1.1 / Build 2.** Die signierte APK enthält der [Release 1.1](https://github.com/PolaroidK/Apps-Normal/releases/tag/bella-cucina/v1.1). Die APK auf dem Gerät öffnen und gegebenenfalls die Installation aus dieser Quelle erlauben. Die Weboberfläche und Einrichtung beschreibt die [Web-Anleitung](project/bella-cucina/docs/WEB.md). Nach dem Start die Rezeptübersicht öffnen. [Alle Funktionen und Entwicklungswege](project/bella-cucina/UEBERBLICK.md).

### InstaSave

![InstaSave: Startseite](project/instasave/docs/screenshots/store/01_start.webp)

InstaSave speichert öffentliche Instagram-Reels, Videos und Fotos sowie Facebook-Reels auf Android. Links lassen sich einfügen oder teilen; gespeicherte Medien sind in einer Galerie und einem integrierten Player verfügbar. Neue Downloads benötigen Internet und sind von externen Diensten abhängig. Private Inhalte und Inhalte mit Anmeldung werden nicht unterstützt.

**Version 1.1 / Build 2.** Die signierte APK aus dem [Release 1.1](https://github.com/PolaroidK/Apps-Normal/releases/tag/instasave/v1.1) auf dem Gerät öffnen und bei Bedarf die Installation aus dieser Quelle erlauben. Zum Einstieg einen öffentlichen Link einfügen und **Herunterladen** wählen. [Installation, Daten und Entwicklung](project/instasave/UEBERBLICK.md).

### Solvex

![Solvex: App-Katalog mit Beispieldaten](project/solvex/docs/screenshots/store/01_uebersicht.webp)

Solvex stellt freigegebene Apps und Updates bereit. Nutzer durchsuchen den Katalog und installieren verfügbare Apps; Publisher und Administratoren verwalten Einträge, Versionen und Freigaben über das Web-Dashboard. Eine Begleitapp unterstützt Wear OS; das Dashboard enthält außerdem einen gesondert freigeschalteten Windows-Katalog.

**Version 2.7 / Build 33.** Die Begleitapp benötigt Wear OS ab API 35. Der [Release 2.7](https://github.com/PolaroidK/Apps-Normal/releases/tag/solvex/v2.7) enthält die signierten APKs für Smartphone und Uhr. Nach der Installation mit dem Solvex-Konto anmelden und unter **Entdecken** nach freigegebenen Apps suchen. [Einrichtung und Funktionen](project/solvex/UEBERBLICK.md).

### PlanSync

![PlanSync: Dienstplan mit synthetischen Beispieldaten](project/plansync/docs/screenshots/store/01_dienstplan.webp)

PlanSync synchronisiert Dienstpläne zwischen Android-Smartphone, Wear-OS-Uhr und Browser. Die Anwendung zeigt Tages-, Wochen- und Monatsansichten, Arbeitszeit und Urlaub sowie einen Vergleich mit einer zweiten Person. Die Uhr bietet ein Tile und Komplikationen.

**Version 5.0 / Build 43.** Die Uhr-App benötigt Wear OS ab API 35; App und Uhr werden getrennt installiert. Anmeldung und Synchronisierung benötigen das bestehende Firebase-Projekt. Der [Release 5.0](https://github.com/PolaroidK/Apps-Normal/releases/tag/plansync/v5.0) enthält die signierten APKs für Smartphone und Uhr. [Einrichtung, Funktionen und Downloads](project/plansync/UEBERBLICK.md).

## Zusammenspiel und Daten

Solvex dient als Katalog und Verteilplattform für freigegebene Apps. Bella Cucina nutzt Firebase für Rezeptdaten und kann Zutaten an die separat betriebene Korbi-App übergeben; InstaSave speichert Downloads im öffentlichen Geräteordner. Konten, Freigaben und Zugangsdaten werden nicht durch das Zusammenführen der Quellen vereinheitlicht. Die Aufnahmen zeigen echte Oberflächen mit Beispieldaten.

## Entwickeln und prüfen

Jeder Android-Bereich hat einen eigenen Gradle Wrapper. Aus dem Repository-Stamm beispielsweise:

```powershell
.\project\bella-cucina\gradlew.bat -p project\bella-cucina lint testDebugUnitTest assembleDebug
.\project\instasave\gradlew.bat -p project\instasave lintDebug testDebugUnitTest assembleDebug
.\project\solvex\gradlew.bat -p project\solvex lint testDebugUnitTest assembleDebug
.\project\plansync\gradlew.bat -p project\plansync lint testDebugUnitTest assembleDebug
```

Dafür werden JDK 21 und das Android SDK benötigt. Die npm-Pakete für Web und Firebase prüfen sich mit `npm test` (Stufen 1 und 2) und `npm run test:changed` (Funktionstests nach Änderung); die Stammprüfung des ganzen Repositorys läuft mit:

```powershell
python -B project/tools/check_repository.py
```

Lokale Ausgaben liegen unter `build/<bereich>/`; Signieren und Ablegen der veröffentlichten Releases beschreibt die [Signieranleitung](project/docs/SIGNIERUNG.md). Teststufen, gemeinsame Werkzeuge, Workflows, benötigte Secrets und der Release-Ablauf stehen in der [gemeinsamen Entwicklungsanleitung](project/docs/ENTWICKLUNG.md), die Voraussetzungen je Produkt in dessen Überblick. Die [Regeldatei](agent-rules.json) gilt für alle Bereiche.

## Hilfe, Mitwirken und Lizenz

Hilfe und Fachanleitungen sind in den jeweiligen Produktübersichten verlinkt. Fehler bitte als [Issue](https://github.com/PolaroidK/Apps-Normal/issues) mit Produktversion und reproduzierbaren Schritten beschreiben, ohne Zugangsdaten oder persönliche Inhalte. Sicherheitslücken nach [SECURITY](SECURITY.md) privat melden. Änderungen und Beiträge mit dem Projektverantwortlichen abstimmen.

Für den eigenen Code ist keine öffentliche Lizenz hinterlegt. Fremdbestandteile behalten ihre jeweiligen Lizenzen; die Bereiche nennen sie in ihrer THIRD_PARTY_NOTICES.md. Verantwortlich ist [PolaroidK](https://github.com/PolaroidK).
