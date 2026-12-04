# Änderungen

Alle veröffentlichten Änderungen an PlanSync werden in dieser Datei
dokumentiert, neueste Version zuoberst. Der oberste Versionsabschnitt wird beim Build
als `assets/changelog.txt` in die APK gelegt; der Solvex Store füllt daraus
den Changelog des Store-Eintrags vor.

Der aktuelle Stand ist **5.0 / Build 43**; der zugehörige Versionstag ist `plansync/v5.0`.

## Version 5.0 – 3. Dezember 2026

- Smartphone- und Uhr-App sind auf Android 17 (API 37) ausgerichtet.
- Wartungsversion ohne neue Funktionen; Dienstpläne und Kopplungen bleiben unverändert.

## Version 4.9 – 30. November 2026

- **Neue Frühschicht bei B&O:** Der Dienstplan bietet jetzt Früh von 06:00 bis 14:30 Uhr an. Die Frühschichten sind nach Beginn nummeriert: Früh 2 (06:30), Früh 3 (07:00) und Früh 4 (08:00). Bisher gespeicherte Schichten behalten ihre Zeiten und bekommen nur die neue Bezeichnung. Die App überspringt Einträge mit einer ihr unbekannten Schichtart, statt den Dienstplan nicht mehr zu laden.
- **Überarbeitete Web-App:** Der Dienstplan im Browser ist auf dem Handy lesbar, zeigt bei vielen Schichten „+ weitere“, verdeckt beim Planen keine Tage mehr und bietet eine dunkle Darstellung, die mit der App abgestimmt ist. Am PC bilden Kennzahlen und Dienstplan eine ruhige Fläche; Meldungen verschieben den Plan nicht mehr. Kopfband und Monatsleiste verwenden warme Neutraltöne, damit die Personen- und Statusfarben klar hervortreten; farbige Akzente folgen dem gewählten Farbschema. Eine kompakte Wortmarke mit flachem Kalender- und Sync-Zeichen ersetzt das bisherige Logo im Dienstplan und auf der Anmeldeseite; im angemeldeten Bereich entfällt der Slogan. Jede Person hat im Dienstplan eine feste Zeile – die eigene oben, die Partnerin oder der Partner darunter –, auch an Tagen, an denen nur einer einen Eintrag hat. Jeder Block nennt den Namen ausgeschrieben in der Farbe der Person – links neben der Schicht, in schmalen Blöcken darüber; die Partnerseite hat ein eigenes Indigo, das sich von jedem Farbschema abhebt, und eine Legende über dem Kalender nennt die Namen. Angezeigt wird stets der aktuelle Name aus der Gruppe, auch bei älteren Schichten nach einer Umbenennung. Tage ohne Eintrag einer Person zeigen eine zarte Umrandung, ausgewählte Tage einen deutlichen Rahmen, und alle Schriften erreichen in jedem Farbschema einen gut lesbaren Kontrast. Die Fläche zeigt die Art: Dienst, Urlaub, Krank, Frei und Notdienst haben jeweils eine eigene Farbe. Alle Blöcke sind gleich hoch, Schicht und Uhrzeit stehen untereinander in der Mitte des Blocks, und Homeoffice ist als „HO“ mit Haus-Symbol markiert – in der Tagesliste ausgeschrieben. Auch Monate mit sechs Wochen passen am PC in die Fensterhöhe; zusätzliche Einträge öffnen eine Tagesliste. Partneranfragen lassen sich jetzt auch im Browser annehmen, ablehnen und trennen – mit denselben Schutzregeln gegen ausgeblendete Dienstpläne wie in der App. Schichten werden vollständig oder gar nicht gespeichert, Fehlermeldungen sind deutsch, und die Schrift wird ohne Drittanbieter geladen.
- **Erneutes Verbinden:** Bestehende gemeinsame Dienstpläne bleiben beim erneuten Verbinden in beiden Richtungen erhalten. Eine leere frühere Fehlkopplung verdrängt keine belegte Gruppe mehr; widersprüchliche Dienstpläne, veraltete Anfragen und fehlende Serververbindungen werden vor einem Wechsel abgefangen. Die Web-App übermittelt die zur Prüfung nötigen Angaben auch bei neuen Partneranfragen.

## Version 4.8 – 15. November 2026

- **Kontowechsel:** Browser und Smartphone verwerfen alte Dienstpläne, offene Eingaben und verspätete Antworten früherer Konten. Entfernte Gruppenmitglieder können keine alten Pläne wieder einblenden.
- **Bereiche löschen:** Eine Schicht um Mitternacht des Folgetags bleibt erhalten, wenn nur der vorherige Tag gelöscht wird.
- **Verlässliche Kopplung:** Partnercodes werden kryptografisch erzeugt und atomar reserviert; Fehler bei Anmeldung, Registrierung und Kopplung bleiben sichtbar.
- **Aktualisierte Grundlage:** Smartphone und Uhr verwenden abgestimmte Bibliotheken und denselben geprüften Solvex-Signierweg; die bestehenden Dienstplan- und Kopplungsfunktionen bleiben erhalten.

## Version 4.7 – 6. November 2026

- **Aktuelles Watch-Tile:** Änderungen vom Handy und aus dem Live-Dienstplan aktualisieren das Tile auch ohne geöffnete Watch-App. Die Uhr lädt ihren Plan bei Bedarf selbst nach und bleibt mit dem gespeicherten Stand offline nutzbar.
- **Schichtwechsel:** Abgelaufene Schichten verschwinden automatisch; Nacht- und Partnerschichten sowie Tageswechsel werden korrekt berücksichtigt.
- **Sicherer Kontowechsel:** Gelöschte Schichten, Abmeldung und neue Konten ersetzen den bisherigen Tile-Stand. Verzögerte Antworten überschreiben keinen inzwischen neueren Plan.
- **Aktualisierte Bibliotheken:** Browser-App, Kopplung und Firebase-Prüfwerkzeuge verwenden korrigierte Abhängigkeiten; Anmeldung, Datenzugriffe und Wear-Kopplung bleiben erhalten.

## Version 4.6 – 24. September 2026

- **Korrekte Monatssollzeit:** Alle Modelle mit Wochenstunden berechnen das
  Monatssoll einheitlich aus den Tagen des Kalenderjahrs. Das berücksichtigt
  Schaltjahre und ersetzt die unzutreffende Pauschale „Wochenstunden × 4“.

- **Profil in der Informationszeile:** Arbeitgeberlogo und Profilzugang sind als erster, flacher Bestandteil in die Kennzahlenzeile verschoben. Der obere Header zeigt dadurch ausschließlich die mittig platzierte PlanSync-Marke.

- **Korrekte Breitenverteilung:** Der integrierte Profilbereich erhält auf großen Bildschirmen eine kompakte feste Breite, sodass die Kennzahlen den verbleibenden Platz wieder gleichmäßig und vollständig nutzen.

- **Flacher zentrierter Header:** Die zusätzliche Header-Card entfällt vollständig. Der Profilzugang mit Arbeitgeberlogo sitzt links, während PlanSync unabhängig von dessen Breite exakt in der Mitte steht.

- **Eindeutiger Profilaufruf:** Der irreführende Dropdown-Pfeil entfällt. Ein Einstellungssymbol und die kürzere Bezeichnung „Profil & Sync“ zeigen klar, dass der Bereich einen Dialog öffnet; Fokus und Mobilansicht sind ebenfalls ruhiger gestaltet.

- **Flacher Profilzugang:** Profil und Einstellungen bleiben direkt in der Kopfzeile erreichbar, verzichten dort aber auf zusätzliche Karten-, Rahmen- und Logo-Rahmenflächen.

- **Reduzierter Kalenderkopf:** Die doppelte Bezeichnung „Dienstplan / Monatsübersicht“ und der zusätzliche Kartenrahmen der Monatsnavigation entfallen. Die Leiste zeigt nur noch die tatsächlich benötigte Navigation und die Arbeitsaktionen.

- **Ruhige Hauptkopfzeile:** PlanSync-Logo, Schriftzug und Profilzugang sind kompakter proportioniert und verwenden dasselbe Höhen-, Abstands-, Rahmen- und Radiensystem wie die Kalenderleiste.

- **Ausgeglichene Kalenderleiste:** Dienstplanbezeichnung, Monatsnavigation und Export- beziehungsweise Planungsaktionen besitzen jetzt einheitliche Höhen, Radien, Abstände und ruhigere Größenverhältnisse.

- **Übersichtlicher PDF-Export:** Monatsnachweis und Jahresarbeitszeit erscheinen als gleichwertige Auswahl mit Zeitraum und klarer Beschreibung. Der Dialog ist kompakter, ruhiger und auf kleinen Bildschirmen leichter bedienbar.

- **Kompakte Bestätigung:** Die Meldung nach dem Speichern des Profils erscheint platzsparend am unteren Bildschirmrand und blendet sich nach kurzer Zeit automatisch aus.

- **Funktionierende Farbauswahl:** Jede Farbwelt wird bereits beim Anklicken sichtbar auf die gesamte Web-App angewendet und lässt sich anschließend speichern. Eine Vorschau benennt die aktuelle Auswahl; ungültige Angaben in anderen Profilbereichen werden beim Speichern verständlich angezeigt statt den Knopf still zu blockieren.

- **Vollständige Wochenkanten:** Beginnt ein Monat mitten in der Woche, erhalten die ersten Tage der zweiten Kalenderzeile jetzt ihre zuvor fehlende obere Trennlinie.

- **Durchgängige Kalenderränder:** Rahmenlinien richten sich jetzt nach dem tatsächlichen Wochentag statt nach der Position eines Monatstags. Dadurch bleiben die Tagesfelder in jedem Monat vollständig begrenzt.

- **Eindeutige Monatsansicht:** Der Kalender zeigt ausschließlich Datum, Feiertage und Schichten des gewählten Monats. Felder für Tage aus Vor- und Folgemonaten entfallen vollständig; der erste Monatstag bleibt unter seinem korrekten Wochentag ausgerichtet.

- **Lesbare Schichtkarten:** Die Schrift in den vergrößerten Schichtflächen wächst auf großen Bildschirmen passend mit. Tage mit drei Einträgen behalten ihre kompakte Darstellung.

- **Ausgefüllte Kalendertage:** Ein oder zwei vorhandene Schichten nutzen auf großen Bildschirmen den gesamten verfügbaren Platz unter dem Datum. Tage mit drei Einträgen bleiben zugunsten der Lesbarkeit kompakt.

- **Passende Kalenderwochen:** Die Monatsansicht zeigt nur noch die tatsächlich benötigten fünf oder sechs Kalenderwochen. Eine vollständig überzählige Woche des Folgemonats entfällt.

- **Logo im Profilzugang:** Das Arbeitgeberlogo ersetzt den Buchstaben-Platzhalter neben Name und Profileinstellungen. Die bisherige zweite Logoanzeige in der Kennzahlenzeile entfällt.

- **Klare Kalenderaktionen:** Technische Verbindungsanzeigen und die doppelte Yves/Alex-Legende entfallen aus der Hauptansicht. PDF-Export und Schichtplanung stehen jetzt gemeinsam als deutlich beschriftete Hauptaktionen bereit; der Arbeitgeber bleibt als kompakte Orientierung sichtbar.

- **Profil & Sync im Web:** Das bisherige lange Formular ist jetzt in die Bereiche Profil, Arbeitszeit, Darstellung sowie Sync & Geräte gegliedert. Kopf und Speicheraktionen bleiben sichtbar, während nur der gewählte Bereich scrollt. Alle bisherigen Einstellungen und Verbindungsfunktionen bleiben erhalten.

- **Feiertage im Web-Kalender:** Feiertage zeigen neben dem Datum jetzt ihren Namen, beispielsweise „Tag der Deutschen Einheit“, statt nur eines Sterns. Das gilt auch für Tage aus dem angrenzenden Monat oder Jahr.

- **Seiteneditor ohne Überdeckung:** Beim Planen und Bearbeiten erhält der Editor auf Desktop-Bildschirmen einen eigenen Bereich rechts. Der vollständige Kalender einschließlich Sonntag bleibt gleichzeitig sichtbar.

- **Kalenderhöhe im Web:** Die Monatsansicht nutzt auf großen Bildschirmen nun auch die freie Fläche bis zum unteren Fensterrand. Alle sechs Kalenderwochen wachsen gleichmäßig mit.

- **Kalender mit Seiteneditor:** Der Kalender nutzt die verfügbare Fläche jetzt als Hauptansicht. Ein Klick auf einen Tag oder eine eigene Schicht öffnet die vollständige Planung in einem ruhigen Seiteneditor; auf kleinen Bildschirmen erscheint er bildschirmfüllend. Mehrfachauswahl, Bearbeiten, Löschen, Zeiten, Pause, Homeoffice, Notdienst, Notiz und PDF-Export bleiben erhalten.

- **Ruhige Web-Planung:** Tage, Schichtwahl, Details und Aktionen sind wieder als vier klar getrennte Schritte angeordnet. Zeiten, Pause und Notiz bleiben zusammen; klare Spalten halten Kalender und Bedienung auch auf sehr breiten Bildschirmen übersichtlich. Alle bisherigen Funktionen bleiben erreichbar.

- **Web-Kalender:** Eigene Schichten lassen sich wieder per Klick oder Antippen bearbeiten. Änderungen bleiben im ausgewählten Eintrag, auch bei Zusatzschichten; andere Schichten am selben Tag bleiben erhalten. Der Bearbeitungsmodus lässt sich ausdrücklich abbrechen.

- **Transparente Logos:** Beim Speichern entfernt PlanSync einen ausreichend einheitlichen, mit dem Bildrand verbundenen Hintergrund automatisch. Bereits transparente Bilder bleiben unverändert; geschlossene helle Flächen innerhalb eines Logos werden erhalten. Das Ergebnis gilt in der App und im PDF-Export.

## Version 4.4 – 11. September 2026

- **Freiwillige Arbeitgeberlogos:** Das Profil bietet für alle Firmen ein optionales Logo, auch bei alleiniger Nutzung. B&O- und DB-Logos lassen sich bewusst auswählen; eigene Bilder können vor dem Speichern vergrößert und im sichtbaren Ausschnitt verschoben werden. Das Logo erscheint im Plankopf, in den bisherigen Logoansichten und im PDF-Export. Ohne Logo bleiben weder Platzhalter noch reservierte Lücken. Entfernen und Abbrechen bleiben jederzeit möglich.

## Version 4.3 – 11. September 2026

- **Durchgängige Farbwelten:** Alle sieben Farbschemata erhalten abgestimmte Hintergründe, Karten, Texte und Konturen in Hell und Dunkel. Auch Untermenüs, Schalter, Eingabefelder, Datumsauswahl und Dialoge folgen der Auswahl. Schiefer, Onyx und Sand unterscheiden sich deutlicher; Beschriftungen und Statusfarben sind kontrastreich. Die Kennfarben der Schichtarten bleiben erhalten.

## Version 4.2 – 11. September 2026

- **Schichteditor:** Kompaktere Abstände vermeiden den kleinen unnötigen Scrollweg bei eingeklappten Zusatzangaben. Bei großer Schrift, geöffneter Tastatur oder zusätzlichen Feldern bleibt das Formular scrollbar. Das aktive Eingabefeld wird über Tastatur und Speicheraktion sichtbar gehalten. Schalter reagieren auf die gesamte Zeile; die feste Speicheraktion folgt auch auf breiten Displays der Formularbreite.

## Version 4.1 – 11. September 2026

- **Monatsansicht:** Die Tagesanzeige zeigt Schichtname und Uhrzeit kompakt auf einer dezenten Fläche mit Schichtfarbakzent. Details und Bearbeitung bleiben direkt erreichbar; ganztägige und fehlende Einträge sind klar benannt.

## Version 4.0 – 9. September 2026

- **Übersichtlicher planen:** Kompaktere Bedienung und klare Schriftgrößen in Tagesplan, Monat und Wochenvergleich. Das Datum steht direkt in der Tageskarte; die folgende Liste beginnt am nächsten Tag. Wiederholte Firmen- und Datumsangaben entfallen. Ganztägige Einträge und Zusatzangaben sind dezenter, Schichtname und Arbeitszeiten bleiben gut lesbar.

## Version 3.9 – 9. September 2026

- **Header:** App-Titel und Einstellungen stehen mittig, unabhängig von seitlichen Aktionen. Das zusätzliche Logo entfällt. Unterseiten und Datenschutz haben ebenfalls zentrierte Titel; auf schmalen Displays erhält Abmelden bei Bedarf eine eigene Zeile.

## Version 3.8 – 9. September 2026

- **Klare Ansichten:** Mein Plan enthält Tag und Monat. Den Wochenvergleich gibt es ausschließlich unter Gemeinsam, mit eigener Wochennavigation. Ohne Partner erklärt eine optionale Einstiegsansicht die Verbindung; eigener Dienstplan und Arbeitszeit bleiben unabhängig nutzbar.

## Version 3.7 – 9. September 2026

- **Einstellungen:** Kompakte Übersicht mit eigenen Seiten für Profil, Arbeitsmodell, Darstellung, Partner, Smartwatch und Hilfe. Aktuelle Einstellungen stehen direkt in der Übersicht. Version, Änderungsverlauf und Rechtliches sind unter „Über PlanSync“ gebündelt; Abmelden ist beschriftet. Der bisherige Berlin-Fußtext entfällt.

## Version 3.6 – 9. September 2026

- **Kalenderbedienung:** Tag, Woche und Monat sind direkt als Reiter sichtbar. Der beschriftete Button „Schicht eintragen“ ersetzt das alleinstehende Plus. Farben folgen dem gewählten Design; der Kopfbereich passt sich an Hoch- und Querformat an.

## Version 3.5 – 8. September 2026

- **Gemeinsam:** Der gemeinsame Dienstplan ist direkt über die Navigation erreichbar. Mein Plan, Gemeinsam und Arbeitszeit stehen unten; die Einstellungen sind über das Zahnrad oben erreichbar. Abmelden bleibt in den Einstellungen verfügbar.

## Version 3.4 – 8. September 2026

- **Navigation:** Mein Plan, Arbeitszeit und Einstellungen sind klar beschriftet und großzügig antippbar. Eine dezente Farbfläche markiert den aktiven Bereich; die Leiste passt sich der Farbauswahl und dem Querformat an.

## Version 3.3 – 8. September 2026

- **Dienstplan:** Die Heute-Karte und klare Schichtzeilen zeigen Zeiten, Pausen und Zusatzangaben übersichtlich. Der Wochenvergleich ordnet beide Personen festen Spalten zu.
- **Gemeinsam frei:** Die Wochenansicht nennt den nächsten ausdrücklich gemeinsam frei geplanten Tag. Fehlende Einträge, Krankheit, widersprüchliche Dienste und hineinreichende Nachtschichten gelten nicht als frei.
- **Monat:** Gegliederte Kalenderwochen ersetzen kleine Schichtkürzel. Der ausgewählte Tag zeigt darunter die eigene Schicht mit Uhrzeit, Details und Bearbeiten; alle Einträge beider Personen bleiben über Details erreichbar.

## Version 3.2 – 7. September 2026

- **Monatsübersicht:** Größere Tagesfelder und verständliche Schichtnamen erleichtern das Lesen. Bei großer Schrift bleibt der Kalender scrollbar.
- **Mehr Platz:** Der kompakte Kopfbereich lässt mehr Raum für den Dienstplan. Die dauerhafte Synchronbestätigung entfällt; Verbindungsfehler bleiben sichtbar.
- **Eigener Dienstplan:** Neue Konten können ihren persönlichen Dienstplan auch ohne Partnerverbindung laden.

## Version 3.1 – 6. September 2026

- **Kalender:** Der Wechsel zwischen Tag, Woche und Monat funktioniert wieder zuverlässig und behält das betrachtete Datum bei.
- **Navigation:** Der Sprung zu heute funktioniert in allen drei Ansichten, auch aus den Einstellungen und der Arbeitszeitübersicht. Die Zurück-Taste führt aus Woche und Monat wieder zur Tagesansicht.

## Version 3.0 – 6. September 2026

- **Firmen und Schichten:** Dieses Update bündelt die erweiterten B&O-Vorgaben mit Früh ab 06:30 Uhr, Mittel 2 und Spät 3 sowie eigene Firmen mit frei benannten Schichten, individuellen Zeiten und Firmenlogos.
- **Arbeitszeit und Urlaub:** Eigene Firmen können in App und Web Wochenstunden mit Arbeitstagen und Feiertagsbehandlung oder ein festes Monatssoll hinterlegen. Änderungen gelten ab dem gewählten Monat. Abwesenheitsstunden und PDF-Auswertungen berücksichtigen das Modell; Urlaub wird je Datum nur einmal gezählt.
- **Schichteditor und Pausen:** Der Smartphone-Editor nutzt die volle Fläche. Zeiten ohne gewählte Vorgabe werden als eigene Schicht übernommen; bewusst gewählte Schichtarten bleiben erhalten. B&O und eigene Firmen erhalten in App und Web 0, 30 oder 45 Minuten als änderbaren Pausenvorschlag. Die DB-Pausenregel bleibt unverändert.
- **Kalender:** Die Smartphone-App bietet Tag, Woche und Monat, einschließlich Monatsdetails und Querformat. Die Wochenansicht zeigt Namen in festen Spalten und unterscheidet fehlende Einträge von „Frei“. Schrift und Kontraste sind verbessert; lange Schichtnamen erhalten passende Kurzformen.
- **Geräteübergreifend:** Die Uhr bleibt direkt mit Firebase verbunden und berücksichtigt individuelle Schichten und Pausen. Store-Beschreibung und alle acht Screenshots bilden den aktuellen Funktionsstand mit vollständigen App-Ansichten ab.

## Version 2.9 – 6. September 2026

- Die Wochenansicht zeigt jede Person in einer festen Spalte und nennt den Namen auch bei einzelnen Schichten. Fehlende Einträge heißen ausdrücklich „Kein Eintrag“; „Frei“ steht nur an gespeicherten freien Schichten.

- Lange Personennamen bleiben einzeilig. Lange Schichtnamen verwenden bei Platzmangel verständliche Kurzformen wie „Objektkontr.“; der vollständige Name bleibt im Editor erhalten.

## Version 2.8 – 6. September 2026

- Tages- und Wochenansicht zeigen Schichtnamen, Zeiten und freie Tage größer und mit klaren Kontrasten in hellen und dunklen Themen. Schichtfarben bleiben als Kennzeichnung erhalten.
- Wochenkarten lassen längere Schichtnamen umbrechen; Pausen und Nettozeiten sind besser lesbar.

## Version 2.7 – 6. September 2026

- Eigene Firmen erhalten ein Arbeitszeitmodell mit regelmäßigen Wochentagen und Feiertagsbehandlung oder einem festen Monatssoll. Änderungen gelten ab dem gewählten Monat; frühere Monate behalten ihr bisheriges Modell.
- Firmenlogos lassen sich in App und Web auswählen, ersetzen und entfernen. Das verkleinerte Logo wird im Firebase-Profil gespeichert und im PDF verwendet.
- Urlaub wird pro Datum nur einmal gezählt. Abwesenheitsstunden richten sich nach dem Arbeitszeitmodell, auch im Android-PDF. B&O und DB behalten ihre Sollzeitregeln.

## Version 2.6 – 5. September 2026

- Die Editoren auf Smartphone und im Browser schlagen bei B&O und eigenen Firmen bis einschließlich sechs Stunden keine Pause, bei mehr als sechs Stunden 30 Minuten und bei mehr als neun Stunden 45 Minuten vor. Manuelle Änderungen bleiben erhalten, mit „Automatisch“ lässt sich die Vorbelegung wieder einschalten.
- Individuelle B&O-Pausen werden gespeichert und bei Arbeitszeit, PDF und auf der Uhr berücksichtigt. DB Sicherheit behält seine bisherige Pausenregel.

## Version 2.5 – 5. September 2026

- Der Schichteditor nutzt die volle Bildschirmfläche mit getrennten Bereichen für Schicht, Datum und Zeiten. Zusatzangaben lassen sich aufklappen; Speichern bleibt erreichbar.
- Ohne gewählte Vorgabe werden eingegebene Zeiten automatisch als eigene Schicht übernommen. Bewusst ausgewählte oder bereits gespeicherte Schichtarten bleiben bei Zeitänderungen erhalten. Eigene Namen sind optional; Abwesenheiten sind klar getrennt.
- Beim Ändern von Datum oder Schichtart wird der bisherige Eintrag ersetzt, damit keine alte Kopie zurückbleibt. Ganztägige Einträge erzeugen keine künstliche 24-Stunden-Schicht.

## Version 2.4 – 5. September 2026

- Auf dem Smartphone lassen sich Tag, Woche und Monat über eine kompakte Ansichtsauswahl öffnen. Beim Wechsel bleibt das betrachtete Datum erhalten.
- Die Monatsansicht beginnt montags und zeigt eigene und gemeinsame Schichten in festen Zeilen. Ein Tipp auf einen Tag öffnet vollständige Namen, Zeiten und Bearbeitungsmöglichkeiten; auch leere Tage lassen sich direkt planen.
- Im Querformat erhält der Kalender mehr Platz und zeigt zusätzliche Schichtangaben. Ansicht und Datum bleiben beim Drehen erhalten.

## Version 2.3 – 5. September 2026

- B&O bietet jetzt Früh von 06:30 bis 15:00 Uhr, Früh 2 von 07:00 bis 15:30 Uhr und Früh 3 von 08:00 bis 16:30 Uhr. Mittel 2 von 10:30 bis 19:00 Uhr und Spät 3 von 14:30 bis 23:00 Uhr ergänzen den Plan; jede Gruppe ist nach Beginn sortiert. Bestehende Schichtzeiten bleiben erhalten.
- Andere Firmen erhalten einen eigenen Namen und frei benennbare Einträge mit individuellen Zeiten und Pausen. Bereits verwendete Schichten können wieder übernommen werden; Kalender, Uhr, Benachrichtigungen und PDF berücksichtigen die eigenen Bezeichnungen.

## Version 2.2 – 5. September 2026

- Die Urlaubsübersicht aktualisiert sich jetzt auch nach Änderungen am Jahresanspruch, am Übertrag und an bereits vor PlanSync genommenen Urlaubstagen, ohne dass dafür der Monat oder der Dienstplan geändert werden muss.

## Version 2.1 – 25. August 2026

- **Der Hinweis zum Datenschutz kommt nicht mehr doppelt.** Wer beim Anlegen des Kontos bestätigt hatte, die Erklärung gelesen zu haben, wurde unmittelbar danach noch einmal dasselbe gefragt: Das Häkchen wurde nirgends festgehalten. Jetzt schon.
- **Die Bestätigung gilt jetzt auf allen Geräten.** Sie lag bisher nur auf dem Gerät, auf dem sie gegeben wurde – im Konto stand nichts davon, und jedes weitere Gerät fragte erneut. Sie wird nun im Konto vermerkt und von dort übernommen.
- **Die Uhr zeigt wieder an, wenn sie nicht gekoppelt ist.** Ein Plan vom Handy galt bisher als Anmeldung. Damit verschwand die Kopplung aus der Ansicht, und die Uhr blieb dauerhaft auf dem Stand, den das Handy zuletzt herübergereicht hatte – ohne dass sich das ändern ließ. Jetzt ist erkennbar, woher die Daten stammen, und die Kopplung bleibt erreichbar.
- **Die Uhr springt beim Öffnen auf den heutigen Tag.** Wer sie am Vortag zuletzt benutzt hatte, sah am Morgen weiterhin den gestrigen Plan.
- **Die Ansicht auf der Uhr ist auf das Wesentliche umgestellt.** Der Tag steht als „Heute“ oder „Morgen“ über den Schichten, die Pfeile zum Blättern treten zurück, und beide Schichten sind ohne Scrollen zu sehen. Ein farbiger Streifen zeigt die Schichtart, bevor man den Text liest.
- **Eine Schicht auf der Uhr lässt sich antippen.** Sie klappt dann Dauer und Notiz auf; die Notiz war auf der Uhr bisher gar nicht zu sehen.
- **Freie Tage stehen nicht mehr mit „00:00 – 00:00“ in der Liste.**
- **Scheitert die Kopplung, sagt die App jetzt woran.** Bisher stand dort in jedem Fall derselbe Satz – ob die Anmeldung abgelaufen war, der Dienst gerade nicht antwortete oder schlicht das Netz fehlte. Jetzt benennt die Meldung den Grund.
- **Wer die Uhr an der Uhr entkoppelt, kann sie danach wieder koppeln.** Das Trennen wirkte nur auf der Uhr selbst; im Konto blieb sie als gekoppelt vermerkt, und das Handy bot deshalb keinen neuen Kopplungscode mehr an. Die Uhr trägt die Trennung jetzt auch im Konto ein.

## Version 2.0 – 23. August 2026

- Der Eintrag im Solvex Store bekommt Beschreibung und Symbol jetzt aus der App
  selbst. Beides muss nicht mehr von Hand im Dashboard gepflegt werden und bleibt
  damit immer auf dem Stand der ausgelieferten Fassung.

## Version 1.9 – 23. August 2026

- Der Eintrag im Solvex Store zeigt jetzt Bilder aus der App selbst. Sie werden
  bei jeder sichtbaren Änderung neu aufgenommen und müssen nicht mehr von Hand
  hochgeladen werden.

## Version 1.8 – 14. August 2026

- Die WebApp lässt sich installieren. Damit merkt sich Chrome Fenstergröße und
  Maximierung, was über eine bloße Verknüpfung nicht ging.
- Der Changelog im Solvex Store wird jetzt automatisch aus der App übernommen
  und muss nicht mehr von Hand nachgetragen werden.

## Version 1.7 – 11. August 2026

- Wochenansicht lässt sich schieben. Sieben Tagesreihen brauchen mehr Höhe als
  verfügbar; ohne Bildlauf war der Samstag angeschnitten und der Sonntag gar
  nicht erreichbar. Bei mehreren Schichten am selben Tag steht jetzt der Name
  auf der Karte.
- Fehler behoben: Die neue Regel für Wear-Sitzungen griff direkt auf
  `request.auth.token.wear` zu. Konten ohne diesen Anspruch – also Handy und
  WebApp – konnten dadurch nichts mehr speichern. Der Anspruch wird jetzt mit
  Vorgabewert gelesen.
- Firestore-Regeln werden mit `npm test` in `firebase/tests/` gegen den
  Emulator geprüft: Handy schreibt, Uhr liest nur, gesperrte Sammlungen bleiben
  gesperrt. CI führt die Prüfung mit.
- Wear-Kopplung abgesichert: sechsstelliger Zufallscode aus kryptografischer
  Quelle, nur als Hash gespeichert, genau einmal einlösbar, je Konto nur ein
  gültiger Code, fünf Fehlversuche je Aufrufer in 15 Minuten und CORS nur noch
  für die eigene WebApp. Die Uhr zeigt jetzt sechs Eingabefelder und
  unterscheidet ungültigen Code, Sperre und fehlende Verbindung.
- Die Regeln der Wear-Kopplung liegen in `firebase/functions/pairing.js` und
  sind mit Unit-Tests abgedeckt; CI führt sie mit aus.
- Sitzungen der Uhr dürfen in Firestore nur noch lesen. Das Anmeldetoken aus
  der Kopplung trägt dafür den Anspruch `wear`; jeder Schreibzugriff ist für
  solche Sitzungen gesperrt.
- `notification_state` und `notification_batches` sind für Clients vollständig
  gesperrt; sie gehören allein den Cloud Functions.
- Keep-Regeln für R8 zusammengestrichen: Die Firestore-Regeln liegen jetzt
  einmalig in `core/model/consumer-rules.pro`, die pauschalen Ausnahmen für
  Firebase und Play Services sind entfallen. R8 im vollen Modus steht
  ausdrücklich in `android/gradle.properties`.
- CI in drei Workflows mit Pfadfiltern getrennt (`android-ci.yml`,
  `web-ci.yml`, `firebase-ci.yml`); der Android-Build nutzt jetzt versionierte
  `google-services.json.example` statt einer Kopie im Workflow.
- Bereichsregeln für Web- und Firebase-Teil als eigene `AGENTS.md` ergänzt,
  Ignore-Regeln in der Wurzel gebündelt und die Release-Schritte für die vier
  Versionsstellen dokumentiert.
- Uhr zeigt bei einer Schicht mit eigenem Text jetzt diesen Text statt „CUSTOM"
  und nennt die Berufsschule wie App und WebApp; die Uhr führt dafür keine
  eigene Beschriftungsliste mehr.
- Firestore-Schema als Vertrag in `project/docs/datenformat.md` beschrieben, mit
  maschinenlesbaren Schichtarten und gemeinsamen Prüffällen für die
  Arbeitszeit. Android, WebApp und Cloud Functions werden in Tests dagegen
  geprüft.
- Feiertags- und Urlaubsrechnung aus `ShiftViewModel`, Standardzeiten aus dem
  Eingabedialog herausgelöst und mit Unit-Tests abgedeckt. Jedes Modul hat
  jetzt Tests.
- README auf Produkt und Einstieg gekürzt; Design, Konfiguration und Roadmap
  liegen als eigene Dokumente unter `project/docs/`.
- Repository-Wurzel nach Teilen getrennt: Android-Teil unter `android/`,
  Firestore-Regeln und Cloud Functions unter `firebase/`. Die Gradle-Wurzel
  liegt jetzt in `android/`; in Android Studio wird dieser Ordner geöffnet.
- `AGENTS.md` um die projektspezifischen Festlegungen zu PlanSync ergänzt.
- Repository-Struktur, Sicherheitskonfiguration, Dokumentation und CI an die
  verbindliche Projektordnung angepasst.

## Version 1.6 – 30. Juni 2026

- Monatsanzeige und Begrüßung im Dashboard neu angeordnet.
- Wochenansicht zeigt Tages- und Monatsangaben links deutlich lesbar.
- Maschinenlesbare Changelog-Metadaten für den Solvex Store ergänzt.
