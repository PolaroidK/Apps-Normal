<p align="center"><img src="project/assets/header.png" alt="Apps-Normal – Bella Cucina, InstaSave, Solvex und PlanSync" width="100%"></p>

# Apps-Normal

Vier Anwendungen für Menschen, die Rezepte verwalten, öffentliche Medien speichern, freigegebene Apps installieren oder Dienstpläne synchronisieren möchten. Die Produkte werden unabhängig voneinander versioniert und veröffentlicht.

![Android 15+](https://img.shields.io/badge/Android-15%2B-3DDC84?logo=android&logoColor=white) ![Wear OS](https://img.shields.io/badge/Wear_OS-API_35%2B-4285F4?logo=wearos&logoColor=white) ![Kotlin](https://img.shields.io/badge/Sprache-Kotlin-7F52FF?logo=kotlin&logoColor=white) ![Web](https://img.shields.io/badge/Web-React-61DAFB?logo=react&logoColor=black) ![Firebase](https://img.shields.io/badge/Firebase-Backend-FFCA28?logo=firebase&logoColor=black)

## Produkte

| Produkt | Zweck | Version und Download |
| --- | --- | --- |
| [Bella Cucina](project/bella-cucina/UEBERBLICK.md) | Rezepte sammeln, durchsuchen und kochen, auf Android und im Web | [1.1](https://github.com/PolaroidK/Apps-Normal/releases/tag/bella-cucina/v1.1) |
| [InstaSave](project/instasave/UEBERBLICK.md) | Öffentliche Instagram- und Facebook-Medien auf dem Android-Gerät speichern | [1.1](https://github.com/PolaroidK/Apps-Normal/releases/tag/instasave/v1.1) |
| [Solvex](project/solvex/UEBERBLICK.md) | Eigener App-Store für Android und Wear OS mit Verwaltung im Browser | [2.7](https://github.com/PolaroidK/Apps-Normal/releases/tag/solvex/v2.7) |
| [PlanSync](project/plansync/UEBERBLICK.md) | Dienstpläne zwischen Smartphone, Uhr und Browser synchron halten | [5.0](https://github.com/PolaroidK/Apps-Normal/releases/tag/plansync/v5.0) |

Alle Apps sind mit derselben Solvex-Identität signiert und benötigen Android 15 (API 35) oder neuer, Uhr-Apps Wear OS ab API 35. Die Releases liegen im privaten GitHub-Repository und sind nur mit Zugriff darauf erreichbar. Die APK auf dem Gerät öffnen und bei Bedarf die Installation aus dieser Quelle erlauben. Alle Bilder zeigen echte Oberflächen mit Beispieldaten.

### Bella Cucina

<p align="center"><img src="project/bella-cucina/docs/screenshots/store/01_rezeptauswahl.webp" alt="Bella Cucina: Rezeptauswahl mit Beispieldaten" width="240"></p>

Bella Cucina hilft beim Sammeln, Durchsuchen und Kochen von Rezepten, mit Suche, Favoriten, Portionsanpassung und Küchentimer. Rezepte lassen sich aus Fotos und Webadressen übernehmen; Weboberfläche und App teilen sich dasselbe Firebase-Projekt. Installation, Weboberfläche und alle Funktionen stehen im [Überblick](project/bella-cucina/UEBERBLICK.md).

### InstaSave

<p align="center"><img src="project/instasave/docs/screenshots/store/01_start.webp" alt="InstaSave: Startseite" width="240"></p>

InstaSave speichert öffentliche Instagram-Reels, Videos und Fotos sowie Facebook-Reels; gespeicherte Medien stehen in einer Galerie und einem Player bereit. Zum Einstieg einen öffentlichen Link einfügen oder teilen und **Herunterladen** wählen. Einschränkungen und Daten stehen im [Überblick](project/instasave/UEBERBLICK.md).

### Solvex

<p align="center"><img src="project/solvex/docs/screenshots/store/01_uebersicht.webp" alt="Solvex: App-Katalog mit Beispieldaten" width="240"></p>

Solvex stellt freigegebene Apps und Updates bereit; Publisher und Administratoren verwalten Einträge, Versionen und Freigaben im Web-Dashboard. Nach der Anmeldung mit dem Solvex-Konto unter **Entdecken** nach Apps suchen. Uhr-Begleitapp und Windows-Katalog beschreibt der [Überblick](project/solvex/UEBERBLICK.md).

### PlanSync

<p align="center"><img src="project/plansync/docs/screenshots/store/01_dienstplan.webp" alt="PlanSync: Dienstplan mit synthetischen Beispieldaten" width="240"></p>

PlanSync zeigt Dienstpläne als Tages-, Wochen- und Monatsansicht mit Arbeitszeit, Urlaub und dem Vergleich mit einer zweiten Person; die Uhr bietet ein Tile und Komplikationen. App und Uhr werden getrennt installiert. Einrichtung und Funktionen stehen im [Überblick](project/plansync/UEBERBLICK.md).

## Zusammenspiel

Solvex dient als Katalog und Verteilplattform für freigegebene Apps. Bella Cucina nutzt Firebase für Rezeptdaten und kann Zutaten an die separat betriebene Korbi-App übergeben; InstaSave speichert Downloads im öffentlichen Geräteordner. Konten, Freigaben und Zugangsdaten werden nicht durch das Zusammenführen der Quellen vereinheitlicht.

## Entwickeln und prüfen

Jeder Android-Bereich hat einen eigenen Gradle Wrapper und benötigt JDK 21 und das Android SDK. Aus dem Repository-Stamm beispielsweise:

```powershell
.\project\bella-cucina\gradlew.bat -p project\bella-cucina lint testDebugUnitTest assembleDebug
```

Die npm-Pakete für Web und Firebase prüfen sich mit `npm test` (Stufen 1 und 2) und `npm run test:changed` (Funktionstests nach Änderung); die Stammprüfung des ganzen Repositorys läuft mit:

```powershell
python -B project/tools/check_repository.py
```

Lokale Ausgaben liegen unter `build/<bereich>/`. Teststufen, gemeinsame Werkzeuge, Workflows, Secrets und der Release-Ablauf stehen in der [gemeinsamen Entwicklungsanleitung](project/docs/ENTWICKLUNG.md), das Signieren in der [Signieranleitung](project/docs/SIGNIERUNG.md), die Voraussetzungen je Produkt in dessen Überblick. Die [Regeldatei](agent-rules.json) gilt für alle Bereiche.

## Hilfe, Mitwirken und Lizenz

Fehler bitte als [Issue](https://github.com/PolaroidK/Apps-Normal/issues) mit Produktversion und reproduzierbaren Schritten beschreiben, ohne Zugangsdaten oder persönliche Inhalte. Sicherheitslücken nach [SECURITY](SECURITY.md) privat melden. Änderungen und Beiträge mit dem Projektverantwortlichen abstimmen.

Für den eigenen Code ist keine öffentliche Lizenz hinterlegt. Fremdbestandteile behalten ihre jeweiligen Lizenzen; die Bereiche nennen sie in ihrer THIRD_PARTY_NOTICES.md. Verantwortlich ist [PolaroidK](https://github.com/PolaroidK).
