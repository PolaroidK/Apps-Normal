<p align="center"><img src="project/assets/header.png" alt="Apps-Normal – Bella Cucina, InstaSave, Solvex, PlanSync und Kontaktkur" width="100%"></p>

# Apps-Normal

Fünf Anwendungen für Menschen, die Rezepte verwalten, öffentliche Medien speichern, freigegebene Apps installieren, Dienstpläne synchronisieren oder ihr Adressbuch aufräumen möchten. Die Produkte werden unabhängig voneinander versioniert und veröffentlicht.

![Android 15+](https://img.shields.io/badge/Android-15%2B-3DDC84?logo=android&logoColor=white) ![Wear OS](https://img.shields.io/badge/Wear_OS-API_35%2B-4285F4?logo=wearos&logoColor=white) ![Kotlin](https://img.shields.io/badge/Sprache-Kotlin-7F52FF?logo=kotlin&logoColor=white) ![Web](https://img.shields.io/badge/Web-React-61DAFB?logo=react&logoColor=black) ![Firebase](https://img.shields.io/badge/Firebase-Backend-FFCA28?logo=firebase&logoColor=black)

## Produkte

| Produkt | Zweck | Version und Download |
| --- | --- | --- |
| [Bella Cucina](project/bella-cucina/UEBERBLICK.md) | Rezepte sammeln, durchsuchen und kochen, auf Android und im Web | [1.1](https://github.com/PolaroidK/Apps-Normal/releases/tag/bella-cucina/v1.1) |
| [InstaSave](project/instasave/UEBERBLICK.md) | Öffentliche Instagram- und Facebook-Medien auf dem Android-Gerät speichern | [1.1](https://github.com/PolaroidK/Apps-Normal/releases/tag/instasave/v1.1) |
| [Solvex](project/solvex/UEBERBLICK.md) | Eigener App-Store für Android und Wear OS mit Verwaltung im Browser | [2.7](https://github.com/PolaroidK/Apps-Normal/releases/tag/solvex/v2.7) |
| [PlanSync](project/plansync/UEBERBLICK.md) | Dienstpläne zwischen Smartphone, Uhr und Browser synchron halten | [5.0](https://github.com/PolaroidK/Apps-Normal/releases/tag/plansync/v5.0) |
| [Kontaktkur](project/kontaktkur/UEBERBLICK.md) | Die Wäsche für dein Adressbuch: Handykontakte mit Kontaktkur auf dem PC aufräumen | [1.0](https://github.com/PolaroidK/Apps-Normal/releases/tag/kontaktkur/v1.0) |

Alle Apps sind mit derselben Solvex-Identität signiert und benötigen Android 15 (API 35) oder neuer, Uhr-Apps Wear OS ab API 35. Die Releases liegen im privaten Repository und sind nur mit berechtigter GitHub-Anmeldung erreichbar; Brieftaube holt sie automatisch in die Releases-Ablage. Die APK auf dem Gerät öffnen und bei Bedarf die Installation aus dieser Quelle erlauben. Alle Bilder zeigen echte Oberflächen mit synthetischen Beispieldaten.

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

### Kontaktkur

<p align="center"><img src="project/kontaktkur/docs/screenshots/store/02_verbunden.webp" alt="Kontaktkur: mit einem PC verbunden" width="240"></p>

Die Kontaktkur-App verbindet das Handy im WLAN mit Kontaktkur auf dem PC und hält die Verbindung, bis du trennst. Am PC werden Kontakte bearbeitet, Dubletten zusammengeführt und in ein Konto wie Google umgezogen; die App speichert die Änderungen sicher zurück. Koppeln und Daten beschreibt der [Überblick](project/kontaktkur/UEBERBLICK.md).

## Zusammenspiel

Solvex dient als Katalog und Verteilplattform für freigegebene Apps. Bella Cucina nutzt Firebase für Rezeptdaten und kann Zutaten an die separat betriebene Korbi-App übergeben; InstaSave speichert Downloads im öffentlichen Geräteordner. Kontaktkur arbeitet mit dem Windows-Programm Kontaktkur aus dem Repository Windows-Programme zusammen; beide sprechen den Protokollvertrag `project/kontaktkur/contracts/protokoll.json`, den Windows-Programme führt. Konten, Freigaben und Zugangsdaten werden nicht durch das Zusammenführen der Quellen vereinheitlicht.

## Entwickeln und prüfen

Jeder Bereich liegt unter `project/<bereich>/` mit eigener Version, eigenem Gradle Wrapper und eigenen Prüf- und Release-Wegen. Benötigt werden JDK 21 und das Android SDK, für Web und Firebase Node.js 24. Aus dem Repository-Stamm:

```powershell
python -B project/tools/check_repository.py
.\project\bella-cucina\gradlew.bat -p project\bella-cucina lintDebug testDebugUnitTest assembleDebug
```

Releases baut und veröffentlicht ausschließlich GitHub: Der Release-Weg `<bereich>-release.yml` wird manuell auf dem Bereichstag `<bereich>/v<Version>` gestartet; ein Tag-Push allein veröffentlicht nichts. Veröffentlichte Releases legt Brieftaube unter `<Dokumente>\Releases` ab, lokale Builds bleiben unter `build/<bereich>/`. Teststufen, gemeinsame Werkzeuge, Workflows und Secrets beschreibt die [gemeinsame Entwicklungsanleitung](project/docs/ENTWICKLUNG.md), Voraussetzungen und Prüfungen je Produkt dessen Entwicklungsanleitung; die Projektregeln stehen in [agent-rules.json](agent-rules.json). Das Signieren beschreibt die [Signieranleitung](project/docs/SIGNIERUNG.md). Das Kopfbild entsteht mit `npm ci --prefix project/tools/kopfbild` und `node project/tools/kopfbild/render-header.mjs`.

## Hilfe, Mitwirken und Lizenz

Bedienung und Fehlerhilfe stehen im Überblick des jeweiligen Produkts. Fehler bitte als [Issue](https://github.com/PolaroidK/Apps-Normal/issues) mit Produkt, Version und nachvollziehbaren Schritten melden, ohne Zugangsdaten oder persönliche Inhalte. Sicherheitslücken nach [SECURITY.md](SECURITY.md) privat melden. Änderungen und Beiträge mit [PolaroidK](https://github.com/PolaroidK) abstimmen.

Für den eigenen Code ist keine öffentliche Lizenz festgelegt. Fremdbestandteile behalten ihre Lizenzen; die Bereiche nennen sie in ihrer THIRD_PARTY_NOTICES.md. Verantwortlich ist Solvex ([PolaroidK](https://github.com/PolaroidK)).
