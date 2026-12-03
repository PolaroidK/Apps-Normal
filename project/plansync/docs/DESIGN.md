# Design

Verbindliche Gestaltungsregeln für jede neue oder geänderte Oberfläche in App,
Uhr und WebApp. Die Gestaltung der WebApp im Einzelnen steht in [WEB](WEB.md).

## Markenidentität

PlanSync muss auch ohne Logo als Planungs- und Dienstplan-App erkennbar
bleiben. Ruhige Kalenderflächen, gut unterscheidbare Zeitblöcke und verlässliche
Statusakzente bilden die visuelle Grundlage.

Neue Screens und Komponenten dürfen die eigenständige App-Optik nicht durch
sichtbare Android- oder Material-Standardoptik verwässern.

## Designsystem

- Jeder sichtbare Screen und jeder neue UI-Zustand nutzt verpflichtend zuerst
  die zentralen Theme-Tokens und die wiederverwendbaren Komponenten des
  Projekts.
- Einzelne Screens erfinden keine parallelen Spacing-, Radius-, Farb- oder
  Komponentenstandards.
- Material 3 darf technisch genutzt werden. Sichtbare Standardoptik ist zu
  vermeiden: Standardkomponenten werden durch projekttypische Flächen, Formen,
  Zustände und Typografie in die Markenwelt integriert.

## Raster und Formen

- **Abstände** folgen verbindlich einem ruhigen Raster: 4, 8, 12, 16, 24, 32, 48
  und 64 dp. Zufällige Einzelabstände sind zu vermeiden.
- **Radien** sind bevorzugt 12, 16, 20 und 28 dp. Pillenformen bleiben
  Suchfeldern, Filtern und hervorgehobenen Aktionen vorbehalten.
- **Typografie** macht die Informationshierarchie sofort erkennbar: klare
  Headlines, ruhige Metadaten, gut lesbare Inhalte, deutliche Unterscheidung
  wichtiger Zustände. Sie wird zentral über das Theme gepflegt.
- **Flächen und Tiefe** entstehen durch Layering, Kontrast, Transparenz und
  feine Konturen. Harte Schatten, überladene Kartenstapel und visuell laute
  Effekte sind zu vermeiden.

## Zustände

Bewusst gestaltet werden mindestens: heute, geplant, frei, Urlaub, Notdienst,
Home Office, synchronisiert, gekoppelt, offline, leer und fehlerhaft.

Zustände werden durch Gewichtung, Layer, Akzente und dezente Animationen
erkennbar, nicht durch rohe Vollflächenfarben.

- **Animation und Haptik** bleiben subtil, performant und zweckgebunden. Haptik
  nur bei bestätigten Aktionen mit echtem Mehrwert.
- **Leere und Ladezustände**: keine lieblosen Standard-Spinner oder
  austauschbaren Leerzustände. Projekttypische Skeletons, Empty States und
  Ladeflächen sind bevorzugt.

## Darstellungen

- Hell- und Dunkelmodus sind gleichwertige Produktoberflächen. Beide brauchen
  ruhige Layer, ausreichenden Kontrast und konsistente Akzente.
- Neue Oberflächen berücksichtigen Smartphone-, Querformat- und adaptive
  Darstellung. Bestehende adaptive Layouts dürfen nicht regressieren.
- Die Uhr ist eine eigene Oberfläche mit eigenen Größen: Was auf dem Handy
  funktioniert, wird nicht unverändert auf ein rundes Display übertragen.
- Die Wochenansicht darf sich schieben lassen. Sieben Tagesreihen brauchen rund
  530 dp und passen auf gängigen Geräten nicht vollständig zwischen Kopfbereich
  und Navigationsleiste. Das Monatskürzel unter jedem Tag bleibt trotzdem
  stehen; es wird nicht gegen ein paar gesparte Bildpunkte eingetauscht.

- Der Wechsel zwischen den Ansichten behält das betrachtete Datum bei.
- Der Monatskalender beginnt montags. Eigene und Partner-Schichten haben feste Zeilen; fehlende Einträge werden nicht als freie Tage ausgegeben. Vollständige Angaben und Aktionen öffnen sich beim Antippen als Tagesübersicht.
- Der Kalenderkopf bleibt kompakt: kleine Wortmarke statt großer Begrüßungsfläche.
  Die Begrüßung erscheint nur in der Tagesansicht. Erfolgreiche Synchronisierung
  erhält im Kalender keine dauerhafte Statusleiste; Details stehen in den
  Einstellungen. Synchronisierungsfehler bleiben auch ohne Partner sichtbar.
- Monatsfelder verwenden lesbare Schichtnamen statt Buchstabencodes. Im Hochformat
  stehen je Person zwei feste Textzeilen mit deutscher Silbentrennung bereit;
  im breiteren Querformat eine Zeile. Lange eigene Namen werden mit Auslassungspunkten
  gekennzeichnet und bleiben in den Tagesdetails vollständig lesbar. Bei großer
  Schrift wächst die Mindesthöhe; alle Kalenderwochen bleiben scrollbar erreichbar.
- Im Querformat nutzt die Monatsansicht eine seitliche Navigation und einen kompakten Kopfbereich. Bei knapper Höhe oder großer Schrift bleibt das Raster scrollbar.

- Der Schichteditor öffnet sich im Vollbild. Schicht, Datum und Zeiten sind getrennte Bereiche; Zusatzangaben sind aufklappbar und Speichern bleibt fest erreichbar. Ohne explizite Auswahl werden eingegebene Zeiten als eigene Schicht behandelt, eine gewählte oder gespeicherte Schichtart bleibt bei Zeitänderungen bestehen.

## Produktstimme

Texte wirken knapp, planbar und eindeutig. Zeit-, Schicht- und
Kopplungsinformationen müssen ohne technische Umwege verständlich sein.
Fehlermeldungen benennen die nächste Handlung.

## Qualitätsprüfung

Jede relevante UI-Änderung besteht mindestens Build und Lint. Bei sichtbaren
Änderungen werden Hellmodus, Dunkelmodus und adaptive Darstellung auf Emulator
oder Testgerät geprüft.

**Premium-Messlatte:** Jede UI-Änderung muss Markenidentität, Lesbarkeit, Ruhe,
Konsistenz und wahrgenommene Wertigkeit verbessern. Zusätzliche Komplexität ohne
klaren UX-Mehrwert wird abgelehnt.

## Kalenderkarten und Vorschauen

Wochenkarten zeigen immer den Besitzer. Pro Person bleibt die Spalte fest; fehlende
Datensätze heißen „Kein Eintrag“, niemals automatisch „Frei“. Lange Personennamen
stehen einzeilig mit Auslassungspunkten. Schichtbezeichnungen werden zuerst vollständig,
bei Platzmangel mit verständlichen Kurzformen dargestellt. Textbreite und Schriftgröße
entscheiden, nicht eine pauschale Zeichenanzahl. Editor und Speicherung behalten den Originaltext.

Für „Kontrolle“ dient „Kontr“ aus dem [BABS-Abkürzungsverzeichnis](https://www.babs.admin.ch/dam/de/sd-web/osRuzgRIRWaD/HB-Fhrunterstuetzung202201-de.pdf)
als Grundlage; „Objektkontr.“ und „Obj.kontr.“ sind daraus abgeleitete UI-Kurzformen,
keine behaupteten Normabkürzungen. Weitere bekannte Wortendungen sind „Verw.“ für
Verwaltung ([BVerwG](https://ssl.bverwg.de/rechtsprechung/urteile-beschluesse/zitierungen))
und „Bereitsch.“ für Bereitschaft ([BZKJ](https://www.bzkj.de/resource/blob/241710/fa015762e8e9b4e10b08107f46ccf2ea/praxisbeispiele-data.pdf)).
Unbekannte Bezeichnungen erhalten bei Überlänge Auslassungspunkte.

Visuelle Kurzprüfungen und Live-Vorschauen verwenden die vollständige App-Oberfläche
mit produktiven Bildschirmkomponenten, Kopfzeilen, Navigation und identischen Abständen.
Nur die Daten werden durch lokale Beispieldaten ersetzt. Isolierte Kartenübersichten
werden nicht als Darstellung der App verwendet.


## Navigation

Die Navigation hat die beschrifteten Ziele Mein Plan, Gemeinsam und
Arbeitszeit mit 24-dp-Symbolen und nativen Berührungsflächen; die aktive
Auswahl erhält eine dezente Fläche. Einstellungen sind über das Zahnrad im
Kopfbereich erreichbar, Abmelden im Kopfbereich der Einstellungen. Im
Monatsquerformat stehen dieselben Ziele in einer seitlichen Leiste mit dem
Zahnrad oben.

- **Mein Plan** bietet Tag und Monat als direkt sichtbare Reiter. „Schicht
  eintragen“ ist eine beschriftete Aktion mit ergänzendem Plus-Symbol; bei
  großer Schrift bricht sie in eine eigene Zeile um.
- **Gemeinsam** zeigt den Wochenvergleich mit festen beschrifteten
  Personenspalten und Vor- und Zurückblättern. Ohne Sync-Gruppe erscheint eine
  Erklärung mit Rückweg zum eigenen Plan und Zugang zu den
  Verbindungseinstellungen, keine scheinbar gemeinsame Einzelspalte.
- Der nächste gemeinsame freie Tag erfordert FREE-Einträge aller erkennbaren
  Personen; Krankheit, Urlaub, Konflikte und überlappende Nachtdienste
  qualifizieren nicht.

## Kopfbereich und Größenhierarchie

Der Haupttitel steht unabhängig von seitlichen Aktionen auf der horizontalen
Bildschirmmitte, ebenso die Titel der Einstellungs-Unterseiten, der
Registrierung und des Datenschutzes. Bei wenig Breite oder großer Schrift
erhält Abmelden eine eigene Zeile.

Die Tageskarte enthält das einzige Fokusdatum; die folgende Liste beginnt am
nächsten Tag. Der Schichtname ist hervorgehoben, Arbeitszeiten nutzen
`bodyLarge`, Ganztägig `bodyMedium` und Zusatzangaben `bodySmall`. Die
Bedienzeile verwendet `titleSmall` und eine Textaktion statt einer großen
Farbfläche. Monatszeiten und gemeinsamer Vergleich nutzen dieselben
nachgeordneten Textgrößen.

## Tagesanzeige im Monat

Die eigene Tagesanzeige ist eine inhaltshohe Fläche mit feiner Kontur und
Schichtfarbstreifen. Das Datum bleibt Metadatum, Schichtname und Uhrzeit stehen
zusammen. Details öffnet die vollständige Tagesübersicht, das Stiftsymbol
bearbeitet die eigene Schicht; ohne Eintrag erscheint ein Plus. Weitere eigene
Schichten bleiben über beschriftetes Blättern erreichbar.

## Einstellungen

Die Übersicht enthält kompakte Gruppen mit aktuellen Werten. Profil,
Arbeitsmodell, Darstellung, Partner-Verbindung, Smartwatch, Hilfe und Über
PlanSync öffnen eigene Seiten. Profil und Arbeitsmodell teilen dieselbe
Speicherlogik, zeigen aber jeweils nur ihre Eingaben. Unterseiten haben einen
Rückweg zur Übersicht; Android-Zurück schließt zuerst die Unterseite. Version,
aktuelle Änderungen und Rechtliches liegen unter Über PlanSync.

## Schichteditor

Abschnitte haben 16 dp Abstand, zusammengehörige Felder 8 dp. Die
eingeklappten Zusatzangaben behalten mindestens 48 dp Berührungsfläche. Formular
und feste Speicheraktion sind auf höchstens 720 dp Breite ausgerichtet. Der
Inhalt scrollt nur bei tatsächlichem Überlauf; Schrift und Touch-Ziele werden
nicht verkleinert, um auf kleine Displays zu passen.

## Farbpaletten

Alle sieben Farbschemata definieren sämtliche Material-Farbrollen einschließlich
Container, Konturen, inverser und fester Farben. Flächen sind deckend; Menüs und
Dialoge erben dieselbe Palette. Helle Aktionen verwenden kontrastreiche
dunklere Akzente, dunkle Oberflächen hellere Akzente. Normaler Text erreicht
mindestens 4,5:1 zum zugehörigen Hintergrund. Schichtkennfarben bleiben
semantisch stabil, Statuskennzeichnungen werden für ihre Fläche
kontrastkorrigiert.

## Freiwilliges Arbeitgeberlogo

Das Arbeitgeberlogo ist unabhängig von Firma und Partnerkonto optional. Ein leerer oder ungültiger companyLogo-Wert erzeugt weder Bild noch Ersatzsymbol oder reservierten Abstand. Die Profil-Auswahl bietet hinterlegte B&O-/DB-Bilder ausdrücklich zur freiwilligen Übernahme an; eine Firmenwahl allein aktiviert kein Logo. Ein Firmenwechsel entfernt den bisherigen Logoentwurf, damit kein fremdes Firmenlogo übernommen wird.

Ein gewähltes Logo steht kompakt unter dem zentrierten App-Titel beziehungsweise in der Querformatleiste. Profil und Logoansichten verwenden dieselbe Bildkomponente. Der Bildeditor zeigt den später gespeicherten Ausschnitt im Verhältnis 8:3: zunächst das ganze Bild, danach auf Wunsch Zoom und Verschieben. Vorschau und Export verwenden dieselbe begrenzte Position. Das ursprüngliche Bild wird nicht dauerhaft gespeichert; erneutes Hochladen erlaubt einen neuen Ausschnitt aus dem Original. Übernahme und Entfernung werden erst mit Profil speichern dauerhaft.

Ein ausreichend einheitlicher Hintergrund, der mit dem Bildrand verbunden ist, wird als Transparenz gespeichert und dargestellt. Damit übernimmt die sichtbare Umgebung automatisch die aktuelle PlanSync-Fläche in jeder Farbwelt sowie im Hell- und Dunkelmodus. Bereits transparente Bildbereiche bleiben erhalten. Innenliegende helle Bestandteile des Logos werden nicht über den äußeren Hintergrund hinweg entfernt.
