# Windows-Katalog

Windows besitzt eigene Bereiche. Eine Android-/Wear-Freischaltung öffnet keinen
Windows-Eintrag. Registrierte Nutzer gelangen nach der Anmeldung zum
Windows-Katalog; nur Administratoren sehen die Verwaltungsseiten.

## Bedienung

1. Als Administrator unter **Nutzer** interne Namen vergeben. Diese Namen sehen
   ausschließlich Administratoren; eine leere Eingabe entfernt die Zuordnung.
2. **Windows-Bereiche** öffnen, einen Bereich anlegen und vorhandene Nutzer
   auswählen. Mit internem Namen erscheint keine E-Mail-Adresse; gleiche Namen
   werden durch die Kontokennung unterschieden. Ohne Namen bleibt die Adresse
   maskiert. Bereits bestehende Freigaben vor Registrierung bleiben erhalten.
3. Unter **Windows-Apps → Anwendung hochladen** eine ZIP- oder EXE-Datei wählen.
4. Namen, tatsächliche Version, Kategorie und **Sichtbar für** ausfüllen.
5. Speichern. Nur Konten dieses Windows-Bereichs sehen den Eintrag und dürfen
   ihn herunterladen. Ohne Windows-Freischaltung bleibt der Katalog leer.

Die Version kann ohne erneuten Upload berichtigt werden. Beim Dateiersatz wird
die alte Datei gesperrt; der neue Eintrag wird erst nach geprüfter Dateifreigabe
gespeichert. Vorhandene Einträge ohne Bereich bleiben Administratoren vorbehalten
und müssen ausdrücklich zugeordnet werden. Kein automatischer Datenabgleich
erfindet einen Bereich oder eine fehlende Version.

## Daten und Zugriffsgrenzen

- `windowsAreas/{id}` enthält Name, Beschreibung und `memberEmails`. Nur
  Administratoren lesen und ändern diese Mitgliederlisten.
- `adminUserLabels/{uid}` enthält ausschließlich die interne Namenszuweisung
  mit Änderungszeit und Admin-Kennung. Auch der bezeichnete Nutzer darf diese
  Dokumente nicht lesen. Namen werden weder ins Nutzerprofil noch in Auth oder
  Einladungen kopiert. Beim Löschen eines Zugangs entfernt das Backend den Namen.
  Die Auswahl verwendet weiterhin die registrierte Adresse als Freigabeschlüssel;
  Umbenennen ändert deshalb keine Bereichsrechte. Für Android/Wear gilt dieselbe
  Nutzerauswahl, während die Bereiche und Mitgliedschaften getrennt bleiben.
- `users/{uid}.windowsAreas` und der Auth-Claim `windowsAreas` enthalten eigene
  Windows-Freischaltungen. Der bestehende Nutzertrigger und
  `syncWindowsAreaMembers` führen beide Mitgliedschaftsarten nach.
- `windowsApps/{id}` enthält `name`, `version`, `category`, `areaId`, `areaName`,
  `archivePath`, Dateiangaben, unveränderte Herkunft und Zeitstempel.
  `catalogReady` bestätigt die serverseitig abgeschlossene Dateifreigabe.
- Nicht-Admins fragen nur `catalogReady == true` und ihre einzelnen Windows-
  Bereichskennungen ab. Fehlende und leere Zuordnungen werden nicht freigegeben.
- Dateien liegen unter `windows/`. Ihre Metadaten `windowsCatalogReady` und
  `windowsAreaId` sowie der separate Claim bestimmen das Leserecht. Uploads
  ohne abgeschlossene Zuordnung sind nur für Administratoren lesbar.
- `saveWindowsAppEntry` und `deleteWindowsAppEntry` prüfen die aktuelle
  Admin-Rolle erneut und koordinieren Dateirechte und Einträge. Direkte
  Client-Schreibzugriffe auf den Windows-Katalog sind gesperrt.
- Vorhandene Download-Tokens werden bei Freigabe oder Bereichswechsel durch
  vollständige serverseitige Neuschreibung der Dateimetadaten entzogen.
  Downloads verwenden `getBlob` mit angemeldeter SDK-Sitzung. Dafür muss die
  vorhandene Bucket-CORS-Konfiguration den Dashboard-Ursprung zulassen.
- `deleteWindowsAreaEntry` lässt die Löschung nur ohne zugeordnete Anwendungen
  zu. Die Zuordnungsprüfung erfolgt im Backend, zusätzlich zur Oberfläche.

Der Nutzerprofil-Listener übernimmt neue Mitgliedschaften in derselben Sitzung.
Storage prüft wie bei Android die Claims des vorgelegten ID-Tokens. Der Download
fordert ein frisches Token an; bereits ausgegebene Tokens können bis zu ihrem
Ablauf noch den alten Stand enthalten. Bereits heruntergeladene Dateien können
durch einen späteren Bereichsentzug nicht zurückgerufen werden.

## Versionsuploads und Altdateien

Der Dateiname ohne Versionsanteil bezeichnet dieselbe Windows-Anwendung.
`Werkzeug_1.0.zip` und `Werkzeug_1.1.zip` aktualisieren deshalb denselben Eintrag.
Produktname, Dateityp und Plattformzusätze bleiben Teil der Zuordnung. Mehrdeutige
Alteinträge werden ausdrücklich abgewiesen.

Für Android und Wear gilt zusätzlich die unveränderte Paketidentität. Der
APK-Import übernimmt zuerst den bestehenden Eintrag, sodass ein einzelner
Handy- oder Watch-Upload die andere Variante und ihre Medien erhält.
`saveCatalogAppEntry` schreibt die Änderung und Altdateiaufträge zusammen.
`cleanupReplacedAppFiles` und `cleanupReplacedWindowsFiles` sichern auch spätere
Änderungswege ab. Die Bereinigung vergleicht Objektpfade statt kurzlebiger
Download-URLs und entfernt keine Datei, die noch von einem Katalogeintrag
verwendet wird. Es gibt keinen Schalter zum Behalten ersetzter Altversionen.

## Fehler und Wiederholung

Ein `_catalogMutation`-Wert sperrt parallele Änderungen desselben Eintrags.
`windowsFiles` verhindert die Mehrfachzuordnung einer Datei zu verschiedenen
Einträgen. Ein wiederholter neuer Upload-Abschluss verwendet für denselben
Uploadpfad dieselbe Eintragskennung.

Bei einem abgefangenen Fehler werden vorherige Dateirechte wiederhergestellt;
Dateien und vorhandene Metadaten bleiben erhalten. Alte Freigabetokens werden
dabei nicht wieder aktiviert. Nach einem harten Prozessabbruch bleibt die Sperre
absichtlich bestehen. Die Administration muss dann den Eintrag, seine Datei
und deren `windowsEntryId`/Bereichsmetadaten prüfen, einen konsistenten Stand
wiederherstellen und erst danach die Sperre mit dem Admin-SDK entfernen. Keine
automatische Freigabe allein wegen eines abgelaufenen Zeitlimits.

Schlägt nur die spätere Löschung einer bereits gesperrten Altdatei fehl, meldet
die Oberfläche die ausstehende Bereinigung ausdrücklich. Die dauerhafte Queue
`catalogFileCleanup` behält den Auftrag; `retryCatalogFileCleanup` bearbeitet
offene Löschungen alle 15 Minuten erneut. Browser und Login-Sitzung sind dafür
nicht erforderlich. Nicht fertiggestellte
Uploads bleiben gesperrt und können nach Prüfung von Herkunft und fehlender
Katalogreferenz administrativ bereinigt werden. Die Android-Speicherpflege darf
Windows-Dateien weiterhin nicht pauschal löschen.

## Lokale Prüfung und Vorschauaufnahmen

Vorausgesetzt werden Node 24 ab 24.12.0, JDK 21+ und das zum Playwright-Paket
passende Chromium; die Parser-Fixtures beschreibt
[ENTWICKLUNG](ENTWICKLUNG.md#prüfen). Vom Repository-Stamm:

```powershell
npm run test:acceptance --prefix project/solvex/firebase/rules-tests
```

Der Aufruf ist die Abnahme (Stufe 4): Er startet Auth-, Firestore- und
Storage-Emulatoren mit `demo-solvex-rules-test`, führt die Admin-SDK- und
Windows-Katalog-Läufe der Functions aus und prüft den echten React-Client in
Headless-Chromium. Nur
das isolierte Testbundle verbindet die Firebase-SDKs mit den Emulatoren; der
ausgelieferte Build enthält keine Emulator-Verbindung. Die Callables laufen über
ihren echten Handler mit am Auth-Emulator geprüften Tokens; das belegt keine
produktive IAM- oder Gateway-Konfiguration. Der Teststarter entfernt
Produktionszugangsdaten aus seiner Umgebung.

Browserfälle: internen Namen speichern und nach Neuladen anzeigen, benannte
Nutzer ohne sichtbare E-Mail auswählen, gleiche Namen unterscheiden, bestehende
Freigaben vor Registrierung erhalten, Namenszugriff als normaler Nutzer abweisen,
Bereich mit Mitglied anlegen, Pflichtzuordnung beim Upload, Kategorie und Version
speichern, Bearbeitung ohne neue Datei, erlaubter Download, Suche,
Kategorie-/Bereichsfilter, entzogenes Mitglied, fehlende Freischaltung,
Android-Freischaltung ohne Windows-Recht und geschützte Verwaltungsrouten.
Regel- und Backendfälle decken zusätzlich fremde Bereiche, direkten Dateizugriff,
Alteinträge, Tokenentzug, Wiederholungen, parallele Bearbeitung, Schreibfehler,
Dateiersatz und Bereichslöschung mit verbliebenen Einträgen ab.

Die CI führt Regeltests, Admin-SDK-Integration und den allgemeinen
Browserdurchlauf aus; die Windows-Fälle laufen lokal.

Die Vorschauen `docs/screenshots/web/windows-katalog.webp` und
`windows-upload.webp` entstehen aus dem echten Dashboard mit erfundenen Daten.
Prüfberichte liegen unter `build/solvex/windows-catalog-verification/`; der Test
ersetzt die versionierten Vorschauen nicht automatisch.

## Bereitstellung

Bereitstellungen erfolgen nur auf ausdrücklichen Auftrag und in dieser Reihenfolge:

1. Zugriffsregeln, Callables und `syncWindowsAreaMembers` gemeinsam
   bereitstellen; der Nutzertrigger führt auch die Windows-Mitgliedschaften nach.
2. Den zugehörigen Dashboard-Stand nach `build/solvex/web/` bauen und
   vom Repository-Stamm mit `node project/solvex/tools/deploy-hosting.mjs --project <Projektkennung>`
   bereitstellen. Bucket-CORS am tatsächlichen Ursprung prüfen.
3. Windows-Bereiche anlegen, Mitgliedschaften nachführen lassen und vorhandene
   Anwendungen bewusst über die Verwaltung zuordnen.
4. Mit einem freigeschalteten und einem ausgeschlossenen Testkonto Katalog und
   Download am Ziel prüfen. Vorhandene Daten nie als beiläufigen Test ändern.
