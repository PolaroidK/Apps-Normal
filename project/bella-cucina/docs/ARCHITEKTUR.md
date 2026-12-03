# Architektur

## Überblick

Bella Cucina besteht aus einer Android-App mit einem Gradle-Modul `:app`, einer
Weboberfläche und einem gemeinsamen Importdienst. Die Gradle-Wurzel liegt in
`project/bella-cucina/`. Ein weiteres Modul entsteht erst bei einem messbaren Bedarf.

## Verantwortungsbereiche

| Bereich | Ort | Verantwortung |
| --- | --- | --- |
| App-Einstieg | `MainActivity.kt`, `data/Datenzugang.kt` | Composition Root und manuelle DI |
| Navigation | `ui/navigation/` | Screens, Android-Launcher und Rückmeldung von Korbi |
| Darstellung | `ui/screens/`, `ui/components/`, `ui/theme/` | Compose-Oberflächen |
| State Holder | `ui/viewmodels/` | Zustand und Benutzeraktionen |
| Repositories | `data/*Repository.kt` | Rezept-, Favoriten- und Kontozugriff |
| SQLite | `data/lokal/`, `data/dao/` | Lokaler Rezept- und Favoritenbestand |
| Cloud | `data/cloud/` | Firebase und Rezeptimport-Endpunkt |
| Korbi-Vertrag | `data/KorbiUebergabe.kt`, `web/frontend/src/korbi.ts` | Versioniertes JSON |
| Datenschutz | `privacy/` | Information und Bestätigung; Repository wird über Datenzugang injiziert |

## Abhängigkeitsrichtung

```text
UI -> ViewModel / Repository -> lokale Datenquelle oder Cloud
Zutaten-Plus -> KorbiUebergabe -> Android-Intent / Web-Link -> Korbi
```

Der Rezeptimport folgt `Screen -> RezeptImportViewModel -> ImportRepository ->
FirebaseImportRepository -> RezeptImport`. Der Screen kennt nur Datenmodelle
und Benutzeraktionen; Kontositzung, Vorschläge, Erkennung, Speichern und Kategorien
laufen hinter der Repository-Grenze. Kontowechsel und Verlassen brechen laufende
Aufträge ab; alte Ergebnisse dürfen die neue Sitzung nicht überschreiben.

Die Rezeptkarte verwendet `FavoritenZugriff` und setzt den gewünschten Zustand
ausdrücklich. Partneränderungen werden beim Aktualisieren eingelesen; Fehler beim
Speichern nehmen die optimistische Anzeige zurück. Fakes testen diese Abläufe
ohne Firebase-Verbindung.

Navigation und Info-Screen synchronisieren über das RezeptRepository. Der Online-Listener gehört dem MainViewModel und läuft nur im Vordergrund.

ViewModels halten keine Android-Kontexte. Plattformaufrufe bleiben am UI-Rand;
das Korbi-Datenformat kennt weder Activity noch Intent. Manuelle DI reicht für
den aktuellen Objektgraphen. Room ist bewusst nicht vorgesehen, siehe
[Entscheidungen](#entscheidungen).

## Datenfluss und Navigation

MainViewModel hält Auswahl und Navigation über `Bildschirm`; `BellaCucinaApp`
stellt das Scaffold, `BellaCucinaNavHost` die Screens. Es gibt keine Route und
keinen Navigationsknopf für eine Einkaufsliste mehr. Ein Verlauf speichert
vorherige Ansichten einschließlich Suchtext, Rezept und Liste; Home leert ihn.

RezeptRepository koordiniert SQLite-Zugriffe. FavoritenRepository sichert
Favoriten und beobachtet Änderungen in Firestore. Die Favoritensicherung
schreibt ausschließlich `favoriten` mit Merge, sodass historische Einkaufsfelder
erhalten bleiben. Für verknüpfte Konten liegt die gemeinsame Auswahl unter
`haushalte/{haushaltId}/bellaCucina/favoriten`; persönliche Auswahl bleibt unter
`users/{uid}/bellaCucina/personalData`. Einzeländerungen laufen in Transaktionen.
Beim Trennen wird die persönliche Auswahl wieder aktiv. Eine dauerhafte Offline-Warteschlange für alle Arten von
Änderungen wird hier nicht zugesichert.

## Einkauf in Korbi

Die Einkaufslisten-UI, ihre ViewModels, Repositories, DAOs und Cloud-Listener sind
entfernt. Das Haushalt-Pairing bleibt für gemeinsame Favoriten erhalten. Bestehende Tabellen und
Cloud-Dokumente bleiben unberührt. Neue Installationen legen keine Einkaufstabelle an.

Das Plus übergibt eine Zutatenzeile, „Alle Zutaten an Korbi senden“ alle
Zutaten in einem Auftrag. Gruppenüberschriften und Leerzeilen werden ausgelassen;
Originaltexte und doppelte Zutaten bleiben erhalten. Beide Aktionen starten
direkt denselben Empfänger mit Rezept-ID, Rezeptname und
Ausbeute. Korbi zerlegt Mengen, wählt die Zielliste und speichert. Android prüft
eine Rückmeldung mit passender Auftragskennung, bevor Erfolg angezeigt wird.
Web öffnet den Custom-Scheme-Link `korbi://import`; der Browser kann eine
Speicherung in Korbi nicht bestätigen.

Vertrag und Empfangsanforderungen stehen in [KORBI-UEBERGABE](KORBI-UEBERGABE.md),
die Entscheidung unter [Entscheidungen](#entscheidungen).

## Küchentimer unter Android

`KochTimerViewModel` zeigt den appweiten Zustand aus `KochTimerRepository` an.
Die Restzeit wird aus einer gespeicherten `SystemClock.elapsedRealtime()`-Ablaufzeit
berechnet; diese Uhr zählt Geräteschlaf mit. UI-Aktualisierungen messen keine Zeit.
`AndroidKochTimer` bindet privaten Einstellungsspeicher, AlarmManager und einen
nicht exportierten Receiver an. `setAlarmClock` weckt Android auch in Doze; ein
Kanal mit Alarm-Audioattributen spielt den vorhandenen Timer-Ton und vibriert.
Bei einer Uhrzeitänderung wird der Alarm aus der monotonen Restzeit neu geplant.
Start und Fortsetzen verlangen Benachrichtigungen mit Ton und genaue Alarme;
fehlende Freigaben führen zur jeweiligen Systemeinstellung.

Es gibt einen Timer pro App. Ein expliziter Neustart ersetzt ihn, ein Schritt-
oder Bildschirmwechsel lässt ihn weiterlaufen. Pause löscht den Systemalarm.
Gespeicherte Kennungen verhindern Meldungen veralteter oder doppelter Alarme.
Prozessende verliert den Timer nicht. Nach Geräte-Neustart wird ein alter Stand
verworfen; er gehört zu einer anderen monotonen Uhr. Erzwungenes Stoppen der App,
nachträglich entzogene Rechte, die Alarmlautstärke und „Nicht stören“ unterliegen
Android und den Systemeinstellungen. Diese Umsetzung gilt für Android;
Browser-Timer haben keine entsprechenden Systemalarm-Garantien.

Während der Laufzeit aktualisiert Android einen nativen Countdown mit
Kochmützen-Symbol, Markenfarbe und „Timer stoppen“. Ab Android 16 beantragt die
App die kompakte Live-Anzeige; Darstellung und Aufklappen bestimmt die
Systemoberfläche. Ältere Systeme zeigen eine laufende Benachrichtigung. Stoppen
verwendet einen nicht exportierten Receiver mit Timerkennung und verlangt keine
Entsperrung. „Timer öffnen“ verwendet einen Activity-PendingIntent ohne Umgehung
der Gerätesperre und führt direkt zum separaten Timerbereich. Dort lässt sich die
Restzeit auch nach einem Prozessneustart anzeigen, pausieren und beenden.

## Lokaler Bestand und Portionswahl

Android startet aus SQLite. RezeptRepository übernimmt nur vollständige, vom Server bestätigte Firestore-Snapshots in einer Transaktion; Cache-Snapshots oder Fehler löschen nichts. RezeptBildRepository hält JPEG-BLOBs (maximal 512 KiB, längste Kante 1200 px) in derselben Datenbank. Bildabfragen sind von Rezeptlisten getrennt; Coil rendert ausschließlich diese Bytes ohne Datei- oder Netzwerkcache. Fehlende und bei Rezeptänderungen als veraltet markierte Bilder werden nur über ein nicht getaktetes Netz geladen. Ein Abbruch erhält alte Bilder und offene Aktualisierungen. Änderungen an Bilddateien müssen auch das Rezeptdokument ändern (idealerweise neue imageUrl).

Im Browser liegen Rezepte und Bild-BLOBs in IndexedDB. Solange keine lokale Kopie vorliegt, rendert die WebApp die `imageUrl` direkt; gespeicherte Bild-BLOBs haben Vorrang. Bilddownloads für die Offline-Nutzung beginnen ausdrücklich per Schaltfläche, weil WLAN browserübergreifend nicht zuverlässig erkennbar ist. Der Service Worker speichert nur die Anwendungshülle; Rezeptdaten bleiben in IndexedDB. Der Browser entscheidet über dauerhafte Speicherung und kann bei Platzmangel nicht geschützte Daten entfernen. Die öffentliche Sammlung benötigt keine Anmeldung; Favoriten und Schreibaktionen weiterhin schon.

Portionsrechner und `web/frontend/src/portionen.ts` skalieren von unveränderten Ausgangsmengen. RecipeDetailViewModel bzw. die Rezeptkarte halten die gewählte Menge. Zutaten und Schritt-Zutaten werden angepasst; freie Anweisungstexte, Zeiten und Packungsgrößen bleiben erhalten. Kochmodus und Korbi erhalten dasselbe angepasste Rezept. Die Entscheidung steht unter [Entscheidungen](#entscheidungen).

Unter „Rezept-Datenbank“ lässt sich der Download in getakteten Netzen freigeben. Standard ist aus. NetzwerkRepository speichert die Wahl im privaten Einstellungsspeicher und kombiniert sie als Flow mit der Verbindung; Ausschalten beendet laufende automatische mobile Downloads.

## Entscheidungen

### Importwerkzeug im Repository

- **Entscheidung:** Das Kommandozeilenwerkzeug liegt unter `tools/rezept-import/`.
  Es ist kein Gradle-Modul, der Android-Build hängt nicht davon ab, und es
  enthält keine Rezepterkennung. Zugangsdaten und Importdateien bleiben außerhalb
  von Git.
- **Grund:** Ein früheres, nur lokal abgelegtes Werkzeug ging verloren und mit
  ihm das Wissen über das Uploadformat. Werkzeug, Datenformat und App-Code liegen
  jetzt zusammen; die Validierung in `upload.py` ist die ausführbare Fassung von
  [DATENFORMAT](DATENFORMAT.md). Dafür stehen die Validierungsregeln zweimal im
  Bereich: im Werkzeug und im Import-Endpunkt.

### Rezeptimport über einen gemeinsamen Endpunkt

- **Entscheidung:** App und WebApp importieren über denselben Cloudflare Worker
  unter `web/worker/`. Er nimmt PDF, Foto oder Text an, liefert ein Rezept im
  erzwungenen Schema zurück und schreibt nicht selbst nach Firestore; erst nach
  der Prüfung im Formular schreibt der Client.
- **Grund:** Schritt-Zutaten-Zuordnung und Zutatengruppen lassen sich per
  Textheuristik nicht zuverlässig erkennen. Ein Erkennungspfad für beide Clients
  vermeidet doppelte Logik; Cloudflare verlangt im kostenlosen Kontingent keine
  Zahlungsdaten. Die Prüfung vor dem Schreiben ist verbindlich, weil der Sync
  lokal löscht, was in `rezepte` fehlt.
- **Folgen:** Laufende Kosten je Import und eine Abhängigkeit von einem externen
  Dienst; fällt er aus, ist nur der Import blockiert. Der Erkennungsschlüssel
  liegt ausschließlich im Worker. WebApp und Worker liegen im selben Bereich,
  weil das Firestore-Schema der gemeinsame Vertrag ist.

### Kein Room für den lokalen Zwischenspeicher

- **Entscheidung:** Die lokale Datenbank bleibt beim direkten SQLite-Zugriff über
  `data/lokal/Datenbank.kt` und die DAOs in `data/dao/`.
- **Grund:** Firestore ist die Quelle der Wahrheit, SQLite nur der
  Offline-Zwischenspeicher mit stabilem Schema. Room brächte KSP und eine
  riskante Migration der bestehenden Datenbank, ohne ein vorhandenes Problem zu
  lösen. Wird die lokale Datenbank je zum eigenständigen Datenspeicher, ist das
  neu zu bewerten.

### Einkauf in Korbi

- **Entscheidung:** Bella Cucina führt keine eigene Einkaufsliste. Zutaten gehen
  als versioniertes UTF-8-JSON an die App Korbi, unter Android per
  Activity-Result-Intent an `com.yvesproductivity.korbi`, im Web über
  `korbi://import`. Das Haushalt-Pairing bleibt für gemeinsame Favoriten.
- **Grund:** Mengenparser und Einkaufssynchronisierung werden nicht in zwei Apps
  gepflegt. Ohne Rückmeldung wird kein Importerfolg behauptet; das Web-Scheme
  garantiert keine Empfängeridentität.

### Rezepte und Bilder dauerhaft lokal

- **Entscheidung:** Android speichert Rezepte und kompakte Bilder (höchstens
  512 KiB) in SQLite, das Web in IndexedDB. Die lokale Kopie ist die Lesequelle;
  automatische Bilddownloads unter Android nur in nicht getakteten Netzen, im
  Web nur auf ausdrücklichen Klick.
- **Grund:** Ein flüchtiger Bildcache reicht für den Offline-Betrieb nicht, und
  der Datenverbrauch soll gering bleiben. Bildersetzungen setzen eine neue URL,
  weil reine Änderungen am Storage-Objekt nicht erkennbar sind.
