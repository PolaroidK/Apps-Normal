# Änderungen

Alle veröffentlichten Änderungen an Solvex werden in dieser Datei
dokumentiert, neueste Version zuoberst. Der oberste Versionsabschnitt wird beim Build
als `assets/changelog.txt` in die APK gelegt; der Solvex Store füllt daraus
den Changelog des Store-Eintrags vor.

## Version 2.7 – 3. Dezember 2026

- Die Uhr-App ist von Cloud-Sicherungen und Geräteübertragungen ausgenommen.
- Nicht genutzte Übertragungswege zwischen Uhr und Smartphone sind entfernt.
- Handy- und Uhr-App sind auf Android 17 (API 37) ausgerichtet.

## Version 2.6 – 24. November 2026

- Handy-App-Details und die Solvex-Updateanzeige zeigen nur noch die Änderungen der Handy-Version.

- Der Bereich „Uhr-Apps“ erscheint bei verbundener Uhr und zeigt freigegebene Watch-APKs automatisch an.

- Administratoren können beim Anlegen eines Kontos in der Handy-App einen optionalen internen Namen hinterlegen. Der Name ist nur für Administratoren sichtbar.

## Version 2.5 – 27. September 2026

- Admins können unter „Nutzer“ interne Namen vergeben und vorhandene Konten in Android-/Wear- und Windows-Bereichen auswählen. Bei zugewiesenem Namen bleibt die E-Mail-Adresse in der Auswahl verborgen. Interne Namen sind ausschließlich für Admins lesbar und verändern keine Bereichsrechte.

- Die Bewertungsübersicht im Web-Dashboard lässt sich wieder öffnen. Ein fehlerhafter Symbolimport hatte im Produktionsbuild eine leere Seite verursacht.

- Uploads mit gleichem Dateinamen und neuer Version aktualisieren den bestehenden App-, Wear- oder Windows-Eintrag. Ersetzte Dateien werden zuverlässig im Backend bereinigt; fehlgeschlagene Löschungen werden erneut ausgeführt und weiterhin verwendete Dateien geschützt.

- Registrierte Konten können im Web-Dashboard Windows-Anwendungen ihrer eigens freigeschalteten Windows-Bereiche finden und herunterladen. Beim Upload sind Bereich, Kategorie und Version verpflichtend; Konten ohne passende Zuordnung bleiben ausgeschlossen.

- Das Dashboard erhält aktualisierte Sicherheitsabhängigkeiten. Der APK-Import
  bleibt einschließlich der Store-Assets erhalten; fehlende App-Icons verwenden
  ein lokales Symbol statt eines externen Platzhalterdienstes.
- Die Dashboard-Anmeldung führt Administratoren zur Verwaltung und normale Konten zum freigeschalteten Windows-Katalog; Verwaltungsseiten bleiben geschützt.

- Neue Store-Einträge melden sich weiterhin bei allen Store-Clients. Updates
  erreichen dagegen nur noch Geräte, auf denen die jeweilige App installiert
  ist; der Abgleich folgt Katalog-, Installations- und Resume-Ereignissen.

- Neue Buildnummer 31: Geräte mit Solvex 2.4 (Build 30) erkennen diese Fassung
  nach der Veröffentlichung als Update.

## Version 2.4 – 11. September 2026

- Der gemeinsame Kopfbereich ist kompakter, sodass Suche, App-Liste und Einstellungen früher beginnen, ohne Logo oder Seitentitel zu drängen.

- Angemeldete Nutzer werden im Header persönlich begrüßt. Die Begrüßung nutzt den aus der Konto-E-Mail erkannten Vornamen und fällt bei ungeeigneten Adressen auf die neutrale Bezeichnung zurück.

- Wenn unter „Entdecken“ keine weitere App verfügbar ist, erscheint nun ein freundlicher und passender Leerzustand.

- Neue Buildnummer 30: Geräte mit Solvex 2.3 (Build 29) erkennen diese Fassung nach der Veröffentlichung als Update.

## Version 2.3 – 10. September 2026

- Ausgewählte Administratoren können Solvex während des Wartungsmodus weiterhin öffnen, damit Entwicklung und Prüfung möglich bleiben.

- Die Wartungsanzeige ist klarer und ruhiger gestaltet. Sie zeigt das Solvex-Logo, den Hinweis und einen optionalen Freigabezeitpunkt ohne überflüssige manuelle Aktualisierung.

- Neue Buildnummer 29: Geräte mit Solvex 2.2 (Build 28) erkennen diese Fassung nach der Veröffentlichung als Update.

## Version 2.2 – 10. September 2026

- Solvex kann während wichtiger Arbeiten zentral gesperrt werden. Statt Anmeldung und Store erscheint ein ruhiger Vollbildhinweis mit optionaler Zeitangabe; die Freigabe wird automatisch übernommen.

- Administratoren steuern den Wartungsmodus in der Web-Verwaltung. Während er aktiv ist, sperrt das Backend den App-Katalog und Bewertungen zusätzlich für normale Konten.

- Neue Buildnummer 28: Version 2.1 (Build 27) erkennt diese Fassung nach der Veröffentlichung als Update.

## Version 2.1 – 9. September 2026

- Watch-Ampel im Header wiederhergestellt: farbiger Verbindungsstatus mit ergänzendem Text.

- Neue Buildnummer 27: Geräte mit Solvex 2.0 (Build 26) erkennen diese Fassung nach Veröffentlichung im Store als Update. Enthält die zuletzt überarbeitete Oberfläche, vereinfachte Aktualisierungen und die Bereinigung der Android-App.

## Version 2.0 – 9. September 2026

- Ungenutzte Oberflächenbausteine und alte Installationshilfe entfernt. Katalogfehler werden abgefangen und mit begrenztem Wiederholungsabstand erneut versucht; beim Kontowechsel werden alte Katalogabfragen abgelöst. Deinstallationen werden ohne unnötige Wartezeit berücksichtigt, Solvex-Mitteilungen führen zu Einstellungen. Der Bildschirm darf wieder normal automatisch ausgehen.

- Der zusätzliche Minuten-Abgleich entfällt. Beim Zurückkehren prüft Solvex den Katalog erst fünf Minuten nach dem letzten erfolgreichen Abruf erneut; manuelles Aktualisieren und Installationsereignisse bleiben sofort wirksam. Solvex-Update prüft beim Öffnen automatisch.

- Solvex-Update nutzt die verfügbare Bildschirmhöhe: Version oben, Status mittig und Aktionen unten. Lange Inhalte bleiben scrollbar.

- Die Schaltfläche „Nach Updates suchen“ im Solvex-Update bleibt beim Prüfen und bei wechselnden Ergebnissen an derselben Stelle; Statusmeldungen erscheinen darunter.

- Die Updates-Liste berücksichtigt den vollständigen freigegebenen App-Bestand unabhängig von Suche und Kategorien. Solvex selbst bleibt im separaten Einstellungsbereich.

- Der Reiter „Konto“ heißt jetzt „Einstellungen“ und hat ein Zahnrad-Symbol. Solvex-Update und Darstellung stehen oben, gefolgt von Benutzerkonto, Administration, Informationen und Rechtlichem.

- Lange App-Beschreibungen lassen sich direkt in der Übersicht mit „Mehr anzeigen“ vollständig aufklappen und mit „Weniger anzeigen“ wieder verkürzen.

- Solvex selbst erscheint nicht mehr in Entdecken, Meine Apps oder den allgemeinen Updates. Unter Konto → Solvex-Update lassen sich neue Solvex-Versionen separat prüfen und installieren.

- Bereits geladene App-Icons erscheinen beim erneuten Start schneller aus dem lokalen Bildspeicher. Neue Icon-Adressen werden weiterhin direkt geladen; unveränderte Adressen werden beim nächsten Laden nach spätestens einem Tag erneut mit dem Server abgeglichen.

- Der Ladebildschirm übernimmt den ruhigen Hintergrund, das Original-Icon und die klare Solvex-Typografie des neuen Designs. Die Startanimation ist kürzer, verwendet keine simulierten Prüfschritte und passt sich Hell/Dunkel an.

- Beim Scrollen in Entdecken und Meine Apps bleiben Suche und Kategorien oben erreichbar, während der große Header verschwindet. Updates behält nur eine kompakte Überschrift im Blick.

- Ein Startabsturz der optimierten Release-Fassung wurde behoben: Der für die Update-Datenbank benötigte Konstruktor bleibt beim Verkleinern der App erhalten.

- Der Header steht offen auf dem Hintergrund, ohne Kartenrahmen; das Original-Icon bleibt erhalten. Der Datenschutzhinweis passt seine Höhe dem Inhalt an und zeigt die gesamte Kurzfassung ohne Scrollen oder großen Leerraum im App-Design, erläutert Firebase, freiwilliges Feedback und lokale Daten verständlicher und speichert die Kenntnisnahme getrennt nach Konto. Die inhaltlich korrigierte Fassung wird einmal erneut angezeigt.
- Die Handy-App hat eine übersichtlichere Oberfläche mit dem unveränderten Solvex-Icon, markantem Header, App-Suche und den vier Bereichen Entdecken, Meine Apps, Updates und Konto. App-Zeilen zeigen kurze Beschreibungen und klar beschriftete Aktionen.
- Detailseiten kehren zum vorherigen Bereich zurück. Beschreibung und Änderungen lassen sich aufklappen; die Hauptaktion bleibt erreichbar. Kontoeinstellungen haben eigene Unterseiten, lesbare Farben im Dunkelmodus und die tatsächliche App-Version.

- Handy-Updates werden nach dem Laden automatisch installiert; Android fragt nur dann nach einer Bestätigung, wenn sie erforderlich ist. Mehrere Aktualisierungen werden nacheinander verarbeitet und nach einem Neustart fortgesetzt. Abgebrochene Installationen können ohne erneuten Download wiederholt werden.

- **Die Ampel zeigt die Verbindung wieder richtig an.** Sie sprang auf dem Handy dauerhaft zwischen Gelb und Rot hin und her und wurde nie grün: Die Uhr durfte ihren eigenen Dienst nicht starten und ließ jede Anfrage unbeantwortet. Jetzt gilt wieder, was gemeint ist -- grün, solange Solvex auf beiden Geräten offen und erreichbar ist, gelb während des Aufbaus, sonst ruhig rot statt blinkend.
- **Die App startet wieder.** Sie stürzte beim Öffnen ab, seit die Kenntnisnahme der Datenschutzerklärung dazugekommen ist: Deren Ablage griff auf die Datenbank zu, bevor der Offline-Speicher eingerichtet war, und die Einrichtung danach nicht mehr möglich ist.
- **Handy und Uhr finden wieder zueinander.** In den ausgelieferten Fassungen blieb die Ampel auf beiden Seiten rot, obwohl beide Geräte gekoppelt waren: Beim Verkleinern der APK wurde die Kennung entfernt, über die sich die beiden Apps gegenseitig erkennen. Sie bleibt jetzt erhalten, und die Ampel zeigt die Verbindung wieder an.
- **Der Hinweis zum Datenschutz kommt nicht mehr doppelt.** Wer beim Anlegen des Kontos bestätigt hatte, die Erklärung gelesen zu haben, wurde unmittelbar danach noch einmal dasselbe gefragt: Das Häkchen wurde nirgends festgehalten. Jetzt schon.
- **Die Bestätigung gilt jetzt auf allen Geräten.** Sie lag bisher nur auf dem Gerät, auf dem sie gegeben wurde – im Konto stand nichts davon, und jedes weitere Gerät fragte erneut. Sie wird nun im Konto vermerkt und von dort übernommen.
- **Das Speichern der Kontodaten löscht die Bestätigung nicht mehr.** Sie stand im selben Dokument und fiel beim vollständigen Überschreiben still mit weg.

## Version 1.18 – 23. August 2026

- Im Vollbild lässt sich jetzt zwischen den Screenshots wischen. Bisher musste
  man das Bild schließen und das nächste einzeln öffnen, weil die Zoom-Geste
  jeden Wisch verschluckte.

## Version 1.17 – 22. August 2026

- Beschreibung und Icon eines Store-Eintrags kommen jetzt ebenfalls aus der
  APK. Beim Veröffentlichen wird damit nichts mehr abgetippt und kein Bild mehr
  von Hand gesucht: Changelog, Beschreibung, Screenshots und Icon liegen alle in
  der Datei, die ohnehin hochgeladen wird.
- Ein Icon wird nur noch ersetzt, wenn es sich tatsächlich geändert hat. Bringt
  eine APK dasselbe Bild mit, bleibt das bisherige liegen.
- Bringt eine APK eines dieser vier Dinge nicht mit, bleibt der bisherige Stand
  stehen. Eine Watch-APK ohne Bilder räumt den Eintrag der Handy-App also nicht
  leer.

## Version 1.16 – 22. August 2026

- Ein Tippen auf einen Screenshot zeigt ihn bildschirmfüllend. Zwischen den
  Bildern wird gewischt, zum Vergrößern gezogen oder doppelt getippt. Bisher
  waren die Bilder nur als schmale, beschnittene Vorschau zu sehen, auf der von
  einer Oberfläche nichts zu erkennen war.

## Version 1.15 – 22. August 2026

- Screenshots eines Store-Eintrags kommen aus der APK: Sie werden beim Build
  eingepackt und beim Hochladen automatisch übernommen, geänderte ersetzen die
  bisherigen. Von Hand lädt niemand mehr Bilder hoch.
- Die Screenshots entstehen selbst aus den Compose-Oberflächen der App, sodass
  niemand sie am Gerät abfotografieren muss.
- Der Changelog eines Store-Eintrags behält jetzt bei jedem Speichern die
  letzten drei Einträge; ältere fallen weg.
- **Bereiche:** Apps lassen sich einem Bereich zuordnen, den nur ausdrücklich
  freigeschaltete Konten sehen. Wer nicht freigeschaltet ist, sieht weder den
  Bereich noch die Apps darin. Freigeschaltet wird über die registrierte
  E-Mail-Adresse, im Dashboard unter „Bereiche".
- Dateien eines solchen Bereichs liegen in einem eigenen Speicherordner, den nur
  Mitglieder lesen dürfen. Wandert eine App nachträglich in einen Bereich,
  werden ihre Dateien verschoben und ihre bisherigen Adressen ungültig.
- Apps in einem Bereich lösen bewusst keine Benachrichtigung aus: Es gibt nur
  ein gemeinsames Meldethema, über das auch Konten ohne Freischaltung Name und
  Paketkennung erführen.

## Version 1.14 – 14. August 2026

- Der Changelog eines Store-Eintrags wird beim Hochladen automatisch aus der
  APK gefüllt, statt jedes Mal abgetippt zu werden.
- Windows-Anwendungen lassen sich bearbeiten und ihr Archiv ersetzen, ohne den
  Eintrag neu anzulegen.
- Einladungen funktionieren wieder: Die Oberfläche ist vollständig, und die
  Registrierung über einen Einladungslink läuft.
- Das Web-App-Verzeichnis holt seine Icons automatisch von der jeweiligen Seite.
- Beim Öffnen des Dashboards blitzt kein Login-Bildschirm mehr auf.

## Version 1.13 – 26. Juli 2026

- Berechtigungen laufen über Custom Claims im Auth-Token statt über eine
  UID-Liste; die Regeln haben kein Catch-all mehr.
- Die Release-APKs sind von 66 auf 6 MB geschrumpft, weil R8 und
  Ressourcen-Shrinking aktiv sind.
- Die Kategorien der Store-Einträge sind vereinheitlicht; die frühere
  Übersetzungstabelle entfällt.
- Der Wear-Vertrag liegt in einem geteilten Modul, wodurch die doppelte
  Behandlung von Watch-Zuständen entfällt.
- Signierte Releases werden wieder in den Ablageordner exportiert.
