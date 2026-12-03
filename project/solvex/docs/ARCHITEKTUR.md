# Architektur

## Überblick

Solvex ist ein bewusst gemeinsam versioniertes Produkt aus zwei Android-Zielen,
einem Web-Dashboard und Firebase-Backend-Komponenten; die Gründe stehen unter
[Entscheidungen](#entscheidungen).

## Komponenten

| Bereich | Verantwortung |
| --- | --- |
| `project/solvex/app` | Android-Handy-App, Composition Root, Navigation, Store-Oberfläche und Integration der Daten-Repositories |
| `project/solvex/wear` | eigenständig installierbare Wear-OS-App und Übertragung von Watch-Paketen |
| `project/solvex/core/wear-contract` | gemeinsame Definition der Wear-Nachrichtenpfade und Capabilities beider Android-Ziele |
| `project/solvex/web` | browserbasierte Administration, Uploads, Nutzer- und Katalogpflege |
| `project/solvex/firebase/functions` | vertrauenswürdige Firebase-Backendlogik und administrative Hilfsskripte |
| `project/solvex/firebase/*.rules` | Autorisierung und Validierung für Firestore und Storage |

Alle Quell- und Build-Eingaben liegen unter `project/solvex/`. Dazu gehören
`project/solvex/firebase.json`, `project/solvex/.firebaserc` und die Firebase-Quellen.
Firebase-CLI-Befehle laufen mit `project/solvex/` als Arbeitsordner. Alle Build-Ausgaben liegen unter `build/solvex/` im
Repository-Stamm, der Vite-Build unter `build/solvex/web/`. Hosting wird
vom Repository-Stamm über `node project/solvex/tools/deploy-hosting.mjs --project solvex-ba8d1`
bereitgestellt, weil die Firebase CLI die Ausgabe außerhalb von `project/solvex/`
nicht selbst auflöst.

Die Android-Module verwenden die vorhandene flache physische Modulstruktur. Beide
sind installierbare Anwendungen mit eigenem Manifest, Namespace und
Ressourcenbestand; daher ist `wear` kein Library-Modul der Handy-App.

## Android-Schichten

Die Handy-App trennt ihre Verantwortungen innerhalb des Moduls:

- `ui` enthält Compose-Oberflächen, Navigation, UI-State und ViewModels.
- `domain` enthält stabile Modelle und Repository-Verträge.
- `data` enthält konkrete Firebase-, Android-, Download- und
  Einstellungsimplementierungen.
- `di` verbindet Verträge und Implementierungen über Hilt.
- `service` enthält Android-Dienste für Messaging und Wear-Kommunikation.

UI-Code greift nicht direkt auf Firebase, DataStore, Paketinstallation oder
Downloads zu. Diese Zugriffe laufen über Repository-Verträge. Die ViewModels
nehmen Benutzeraktionen entgegen und stellen beobachtbaren State für Compose
bereit.

## Datenfluss

```text
Compose UI
  -> ViewModel / Benutzeraktion
  -> Repository-Vertrag
  -> konkrete Datenquelle (Firebase, Android-System, DataStore)
  -> Resultat / Flow
  -> ViewModel-State
  -> Compose UI
```

Firebase Security Rules und Cloud Functions bilden zusätzlich die serverseitige
Vertrauensgrenze. Berechtigungsentscheidungen dürfen nicht allein in Android-
oder Web-UI-Code getroffen werden.

## Navigation

`MainActivity` bleibt der kleine Android-Einstiegspunkt. `SolvexApp` richtet die
Compose-Oberfläche ein, und `NavGraph` besitzt die Screen-Navigation. Features
navigieren über zentrale Ziele statt über direkte Abhängigkeiten untereinander.
Die Wear-App besitzt einen getrennten Activity- und Service-Lebenszyklus.

## Abhängigkeitsrichtung

- UI hängt von Domain-Verträgen ab.
- Data implementiert Domain-Verträge.
- Dependency Injection verbindet beide am Composition Root.
- Die Wear-App hängt nicht vom Handy-App-Modul ab; Kommunikation erfolgt über
  Wear-OS-Schnittstellen und stabile Nachrichtenpfade.
- Web-Dashboard und Functions teilen keine Quellcodedateien mit den
  Android-Modulen. Ihr gemeinsamer Vertrag ist das Firebase-Datenmodell.

## Web-Dashboard

Der Einstieg liegt in `project/solvex/web/src/main.jsx`, das Routing und der Zugriffsschutz in
`project/solvex/web/src/App.jsx`. Jede Datei in `project/solvex/web/src/pages/` entspricht genau einer Route; eine
nicht geroutete Seitendatei gilt als toter Code. Seiten und Komponenten greifen
nicht direkt auf das Firebase-SDK zu, sondern über `project/solvex/web/src/services/`.
`project/solvex/web/src/firebase.js` initialisiert ausschließlich. Der clientseitige
`ProtectedRoute`-Schutz ist eine Bequemlichkeit für die Oberfläche; verbindlich
sind die Security Rules.

## Verträge über Komponentengrenzen

Android und Wear teilen das Kotlin-JVM-Modul `:core-wear-contract`. Web und
Firebase verwenden Schnittstellenverträge; die verbindlichen Arbeitsregeln
stehen in den Solvex-Bereichsregeln von [`agent-rules.json`](../../../agent-rules.json):

- **Firestore-Datenmodell** zwischen App, Web, Functions und Rules
  (`apps`, `users`, `appAreas`, `windowsApps`, `windowsAreas`,
  `apps/{appId}/ratings`). Windows-Bereiche sind von Android-/Wear-Bereichen
  unabhängig; Einrichtung und Zugangsschutz stehen in
  [WINDOWS](WINDOWS.md).
- **Wear-Nachrichtenpfade und Capabilities** zwischen `:app` und
  `:wear`, im
  geteilten Modul `project/solvex/core/wear-contract` definiert statt als Literale verstreut.
- **Storage-Layout** (`apks`, `icons`, `screenshots`, `windows`,
  `restricted`, `web-app-icons`) zwischen Web-Upload,
  Android-Download und `storage.rules`.
- **Push-Nutzlast** zwischen `sendTopicNotification` und der Handy-App,
  festgehalten in `NotificationContract`. Eine angetippte Benachrichtigung führt
  über die mitgelieferte `appId` direkt auf die Detailseite der App. Neue Apps
  werden über ein globales Topic gemeldet; Updates über ein paketgenaues Topic,
  das die Android-App nur für lokal installierte Katalog-Apps abonniert.

Ändert sich ein Vertrag, werden alle beteiligten Seiten im selben Pull Request
angepasst.

Neue Gradle-Module werden erst eingeführt, wenn unabhängige Entwicklung,
Sichtbarkeit, Wiederverwendung oder Build-Zeiten davon messbar profitieren.

## Wiederherstellung und Kontoübergänge

Der Katalog startet fehlgeschlagene Live-Beobachtungen mit 1, 2, 4, 8, 16, 32
und höchstens 64 Sekunden Abstand erneut. Ein Lebenszyklusabbruch löst keine
Wiederholung aus. Konto- und Berechtigungswechsel beenden alte Abfragen und
leeren deren Ergebnisse. Manueller Abruf und Live-Beobachtung haben getrennte
Fehlerzustände; erfolgreiche Abrufe entfernen veraltete Abrufmeldungen.
Deinstallationen aktualisieren den installierten Bestand unmittelbar. Eine
Benachrichtigung über Solvex selbst öffnet dessen Einstellungen.

## Entscheidungen

### Ein Produkt mit vier Komponenten

- **Entscheidung:** Handy-App, Wear-OS-App, Web-Dashboard und Firebase-Backend
  liegen gemeinsam in `project/solvex/`, der einzigen Gradle-Build-Wurzel.
  `web/` und `firebase/functions/` sind keine Gradle-Module.
- **Grund:** Die Teile ändern sich bei Katalog-, Rollen-, Bewertungs- und
  Installationsfunktionen häufig gemeinsam; Datenmodelländerungen werden in einem
  Schritt über alle Seiten geprüft. Eine Aufteilung bräuchte getrennte
  Release-Verträge.

### Firebase-Konfiguration in `firebase/` gebündelt

- **Entscheidung:** Rules, Functions, Regeltests und `storage-cors.json` liegen
  unter `firebase/`; `firebase.json` und `.firebaserc` liegen eine Ebene darüber,
  weil die Firebase CLI dort ihr Projektverzeichnis erkennt. `firebase.json` ist
  die Pfadquelle: Wird eine Datei verschoben, wird sie im selben Commit dort
  nachgezogen.
- **Grund:** Rules, Functions und CORS gehören fachlich zusammen und werden
  gemeinsam bereitgestellt. Ein späteres `firebase init` wird auf diese Struktur
  zurückgeführt.

### Wear-Vertrag als eigenes Modul

- **Entscheidung:** Nachrichtenpfade, Kanal und Capabilities zwischen Handy und
  Uhr stehen nur in `core/wear-contract` (`:core-wear-contract`), einem reinen
  Kotlin-JVM-Modul mit derselben Java-Version wie die Apps. `WearContractTest` hält jeden Wert fest.
  `WatchAgentService` beantwortet alle Protokollnachrichten, `MainActivity` der
  Uhr nur solche, die ihren sichtbaren Zustand betreffen.
- **Grund:** Verstreute Zeichenketten fielen bei Tippfehlern erst zur Laufzeit
  auf, und die Uhr antwortete doppelt. Beide Apps werden getrennt installiert;
  eine Umbenennung braucht deshalb einen Übergang, in dem beide Namen gelten. Die
  Capabilities stehen zusätzlich in den Wear-Ressourcen, weil Play Services sie
  dort liest.
