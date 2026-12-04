# Betrieb und Produktverhalten

Diese Datei beschreibt Bereitstellung, Datenmodell und Produktverhalten von
Solvex. Der Einstieg ist der [Bereichsüberblick](../UEBERBLICK.md).

## Bereitstellung

Bereitstellungen erfolgen ausschließlich auf ausdrücklichen Auftrag.

- **Firebase-Projekt:** `solvex-ba8d1`
- **Live-Hosting:** `https://solvex-store.web.app`
- **Hosting bereitstellen:** vom Repository-Stamm `node project/solvex/tools/deploy-hosting.mjs --project solvex-ba8d1`. Der Helfer verwendet die gepflegte Konfiguration aus `project/solvex/firebase.json` und den Web-Build unter `build/solvex/web/`.
- **Functions deployen:** `firebase deploy --only functions --project solvex-ba8d1`
- **Einzelne Function deployen:** `firebase deploy --only functions:checkWebAppStatuses --project solvex-ba8d1`
- **Regeln deployen:** `firebase deploy --only firestore:rules,storage --project solvex-ba8d1`
- **Arbeitsordner:** Functions- und Regelbefehle laufen aus `project/solvex/`. Hosting wird anschließend separat mit dem oben genannten Helfer vom Repository-Stamm bereitgestellt.

## Bekannte Fehler

- **Speicherpflege:** Das Auflisten von `restricted/` wird von den aktuellen Regeln abgewiesen; geschützte Bereiche werden dadurch übersprungen. Scan-/Löschfehler erscheinen nur im Browserprotokoll. Der Abgleich verwendet vollständige Download-URLs und muss auf stabile Storage-Pfade umgestellt werden, damit Tokenwechsel nicht zu falschen Löschkandidaten führen.

## Rollen, Besitz und Bewertungen

- **Rollenmodell:** Es gibt fachlich nur `admin` und `user`. User dürfen Apps sehen, herunterladen und bewerten. Quer dazu steht die Freischaltung für einen Bereich in `users/{uid}.areas`; sie ist keine Rolle, sondern erweitert nur die Sichtbarkeit (siehe „Bereiche mit eingeschränktem Zugang"). Alle Admins dürfen sämtliche App-, Web-App- und Windows-Einträge sowie Bereiche ändern, ersetzen oder löschen.
- **Besitzerfelder:** Jeder App-Eintrag benötigt `ownerUid` und `ownerEmail`. Vor dem Deploy geänderter Regeln prüft `npm run audit:app-owners -- --project solvex-ba8d1` im Ordner `project/solvex/firebase/functions` den Bestand.
- **Backfill:** Fehlende Besitzerfelder dürfen erst nach Prüfung mit `npm run backfill:app-owners -- --project solvex-ba8d1` ergänzt werden. Der Backfill überschreibt bestehende Besitzerwerte nicht blind.
- **Bewertungen:** Nutzerbewertungen werden unter `apps/{appId}/ratings/{userId}` gespeichert. Die Cloud Function `updateAppRatingSummary` berechnet daraus `averageRating` und `ratingCount`.
- **Bewertungsfelder:** Firestore-Regeln erlauben für Bewertungen `rating`, `userId`, `improvementText`, `displayName`, `email` und `updatedAt`.
- **Storage-Uploads:** Admins dürfen Dateien in den bekannten Storage-Ordnern `apks`, `icons` und `screenshots` erstellen und ersetzen. Das Admin-Recht kommt dort aus dem Custom Claim `admin` im ID-Token, den die Cloud Function `syncAdminClaim` aus der Rolle in `users/{uid}` ableitet. Fest verdrahtete Admin-UIDs gibt es nicht mehr; sie hätten einen Rollenentzug überlebt. Alle Admins dürfen auch Dateien anderer Uploader löschen, einschließlich abgelöster Dateien bei Updates.
- **Rollenwechsel:** Nach einer Rollenänderung übernimmt ein Client den neuen Claim erst mit einem frischen ID-Token — spätestens nach einer Stunde, sofort bei erneuter Anmeldung.
- **Speicherpflege:** Am Button erscheinen Fortschrittsbalken, Prozentwert, aktueller Prüf- oder Löschschritt und die Anzahl gelöschter Dateien.

## Bereiche mit eingeschränktem Zugang

Ein Bereich versteckt Apps vor allen, die nicht ausdrücklich freigeschaltet
sind. Wer nicht dazugehört, sieht weder den Bereich noch die Apps darin – in der
Android-App nicht, im Dashboard nicht und bei direktem Firestore-Zugriff auch
nicht.

- **Ablage:** Firestore-Collection `appAreas` mit `name`, `description` und
  `memberEmails`. Gepflegt wird im Dashboard unter `Bereiche`
  (`project/solvex/web/src/pages/AppAreas.jsx`), Admins vorbehalten.
- **Kein Besitz, anders als bei App-Einträgen.** Jeder Admin darf jeden Bereich
  anlegen, ändern und löschen. Ein Bereich ist eine gemeinsame Einrichtung: Wer
  eine App hineinhängt, muss auch bestimmen können, wer sie sieht — sonst hinge
  jede Freischaltung an der Verfügbarkeit des Erstellers. `ownerUid` und
  `ownerEmail` bleiben unveränderlich und halten fest, wer ihn angelegt hat.
- **Zuordnung:** Jeder App-Eintrag trägt `areaId`. Der leere Text heißt „für alle
  sichtbar"; sonst steht dort die Kennung des Bereichs.
- **Auswahl vorhandener Konten:** Admins vergeben unter „Nutzer“ interne Namen
  und wählen diese in beiden Bereichsverwaltungen aus. Mit Namen erscheint
  keine E-Mail; ohne Namen bleibt sie maskiert. Gleiche Namen werden über die
  Kontokennung unterschieden. `memberEmails` bleibt der technische Schlüssel;
  Namensänderungen verändern keine Freischaltung. Bestehende Freigaben vor
  Registrierung bleiben beim Bearbeiten erhalten und können bewusst entfernt werden.
- **Private Namenszuweisung:** `adminUserLabels/{uid}` enthält `name`, `updatedAt`
  und `updatedBy`. Nur Admins dürfen diese Dokumente lesen und schreiben, auch
  das bezeichnete Konto selbst erhält keinen Zugriff. Nutzerprofil, Auth-Anzeigename
  und Einladungsanrede werden davon nicht verändert. „Leer speichern“ entfernt
  den Namen; `deleteUserAccount` entfernt ihn zusammen mit dem Nutzerprofil.
- **Kontoanlage in der Handy-App:** Unter „Administration“ kann ein optionaler
  interner Name mit bis zu 80 Zeichen vergeben werden. Nutzerprofil und
  Namenszuweisung werden in einer Firestore-Transaktion gespeichert.
- **Ableitung:** `syncAppAreaMembers` und `syncUserAreas` schreiben daraus
  `users/{uid}.areas` für die Firestore-Regeln und den Custom Claim `areas` für
  die Storage-Regeln – dasselbe Muster wie beim Admin-Recht.

**Regeln filtern nicht.** Das ist der Punkt, an dem diese Umstellung hängt: Eine
Abfrage auf `apps` ohne Einschränkung schlägt für ein Konto ohne Admin-Recht
**komplett fehl**, sobald ein gesperrter Eintrag existiert – sie liefert keine
gekürzte Liste, sondern einen Fehler. Alle Clients fragen deshalb je Bereich
einzeln ab:

- Android: `FirebaseAppRepository.getApps()` liest das eigene Nutzerdokument und
  stellt daraus eine Abfrage für den offenen Bestand plus eine je Freischaltung.
- Dashboard: `subscribeToApps` bekommt `{ isAdmin, areas }` und macht dasselbe.
  Ein Admin liest weiterhin ohne Einschränkung.

**Jedes App-Dokument braucht `areaId`.** Ein Dokument ohne das Feld taucht in
keiner der Abfragen auf und wäre im Store verschwunden. Den Bestand prüft und
ergänzt das Verwaltungsskript:

```powershell
npm run audit:app-areas --prefix project/solvex/firebase/functions -- --project solvex-ba8d1
npm run backfill:app-areas --prefix project/solvex/firebase/functions -- --project solvex-ba8d1
```

**Dateien im Storage.** Sie liegen für einen Bereich unter
`restricted/<areaId>/…` statt in `apks`/`icons`/`screenshots`, denn dort darf
jedes angemeldete Konto lesen. Wandert ein Eintrag nachträglich in einen Bereich,
verschiebt die Cloud Function `moveAppFilesOnAreaChange` die Dateien und **vergibt
den Download-Token neu**; die vorherige, offen erreichbare Adresse wird damit
ungültig.

**Was das nicht leistet.** Eine Firebase-Download-Adresse trägt ihren Zugang im
Token und wirkt unabhängig von den Storage-Regeln. Wer eine solche Adresse in die
Hand bekommt, kann die Datei laden, auch ohne Freischaltung. Der Schutz liegt
darin, dass die Adresse nur über den App-Eintrag zu bekommen ist und dieser für
Nicht-Mitglieder nicht lesbar ist – ein Mitglied kann den Link aber
weiterreichen. Vollständig dicht wäre erst, den Objektpfad statt der Adresse zu
speichern und ihn in App und Dashboard zur Laufzeit über das SDK aufzulösen; das
betrifft `AndroidDownloadRepository` und das Laden der Bilder und ist nicht
umgesetzt.

**Benachrichtigungen.** Ein neuer, offener Store-Eintrag geht weiter über das
globale Topic `app_updates` an alle Store-Clients. Ein Update geht dagegen über
ein aus dem Paketnamen abgeleitetes Topic nur an Geräte, auf denen diese
Katalog-App aktiv installiert ist. Die Android-App gleicht die Topic-Abos beim
Laden des Katalogs sowie nach Paketereignissen und beim Wiederaufnehmen ab.
`notifyNewApp` und `notifyAppUpdate` überspringen weiterhin Einträge mit
gesetzter `areaId`: Auch paketgenaue Topics sind keine Zugriffsgrenze, weil FCM
jedes Gerät jedes Topic abonnieren lässt. Mitglieder sehen die App im Store,
bekommen dafür aber keine Push-Meldung.

**Wann eine Änderung wirkt.** Im Store sofort, denn die Regeln lesen das
Nutzerdokument. Für die Dateien im Speicher erst mit einem frischen ID-Token,
spätestens nach einer Stunde – wie beim Admin-Recht auch.

## Changelog aus der APK

Beim Hochladen einer APK liest das Dashboard den Changelog aus der Datei selbst und füllt das Feld vor, statt ihn abtippen zu lassen. Die Auswertung liegt in `project/solvex/web/src/pages/Apps.jsx` (`readApkMetadata`).

**Zwei Quellen, in dieser Reihenfolge:**

1. **`meta-data` im Manifest.** Erlaubte Namen, Groß- und Kleinschreibung egal: `changelog`, `change_log`, `release_notes`, `releaseNotes`, `whats_new`, `whatsNew`, `what_is_new` — jeweils auch mit dem Präfix `de.solvex.` oder `io.solvex.`.

   ```xml
   <meta-data android:name="de.solvex.changelog" android:value="Erster Punkt\nZweiter Punkt" />
   ```

   Der Wert muss **wörtlich** im Manifest stehen. Eine `@string/…`-Referenz kommt beim Parser nur als Ressourcen-Verweis an und wird verworfen.

2. **Datei in der APK**, falls kein `meta-data` gefunden wurde: `assets/…` oder `res/raw/…` mit dem Namen `changelog`, `changes`, `release_notes` oder `whats_new` und der Endung `.txt`, `.md` oder `.json`. JSON darf `{"changelog": "…"}`, `{"releaseNotes": "…"}` oder `{"changes": ["…"]}` sein. In `res/raw/` sind keine Bindestriche im Dateinamen erlaubt.

**Verbindlicher Weg für alle Solvex-Apps:** Der gemeinsame Baustein [android-store-inhalte](../../docs/ENTWICKLUNG.md#store-inhalte) erzeugt `assets/changelog.txt` beim Build aus dem obersten Versionsabschnitt der `CHANGELOG.md`, nur in der Handy-APK. So wird der Text nur an einer Stelle gepflegt.

- Der oberste `##`-Abschnitt muss `Version <versionName> – <Datum>` heißen und Aufzählungspunkte enthalten, sonst bricht der Build ab.
- Umbrochene Punkte werden zu je einer Zeile zusammengezogen, weil der Store jede Zeile als eigenen Punkt anzeigt. `**Fett**`, Links und Backticks werden entfernt.
- Uhr-APKs tragen keinen Changelog; der Eintrag führt die Änderungen der Handy-App.

**Was das Dashboard daraus macht:** Es stellt dem bestehenden Changelog einen Eintrag mit der Kopfzeile `TT.MM.JJJJ · Version 1.15 (Build 22)` voran und behält die letzten drei Einträge. Ist der Eintrag für diese Version schon vorhanden, bleibt der Text unverändert. Eine Watch-APK lässt den Changelog unberührt; Änderungen führt allein die Handy-App, und die Uhr-Ansicht zeigt keine. Ältere Einträge mit `Watch-Version` aus früheren Uploads blendet die Handy-App aus.

**Höchstens drei Einträge, bei jedem Speichern.** Die Kürzung sitzt in `createSavePayload` und nicht nur im APK-Upload; sie greift damit auch bei von Hand bearbeiteten Texten und beim Ersetzen-Dialog. Ein Eintrag beginnt an seiner Kopfzeile `TT.MM.JJJJ · …`; ein Text ohne solche Kopfzeile gilt als ein einziger Eintrag und wird nicht zerschnitten.

## Screenshots aus der APK

Die Store-Screenshots liegen in der APK selbst unter `assets/store-screenshots/`.
Das Dashboard liest sie beim Hochladen aus (`readScreenshotsFromApk` in
`project/solvex/web/src/pages/Apps.jsx`), vergleicht je Bild einen
SHA-256-Hash mit den gespeicherten `screenshotHashes` und lädt nur bei einem
Unterschied neu hoch. Aufnahme und Ordnerregeln stehen in
[VORSCHAU](VORSCHAU.md).

**Was das Dashboard damit macht:**

- **Keine Screenshots in der APK:** Der Eintrag bleibt unverändert. Das ist
  Absicht – sonst löschte eine Watch-APK die Bilder der Handy-App.
- **Gleiche Bilder:** nichts passiert, kein Upload.
- **Geänderte Bilder:** Die APK ist die führende Quelle und ersetzt die ganze
  Reihe. Die abgelösten Dateien werden erst **nach** dem Speichern aus dem
  Storage gelöscht; bricht der Dialog vorher ab, zeigt der gespeicherte Eintrag
  also nie auf fehlende Bilder.

## Beschreibung und Icon aus der APK

Auch die beiden übrigen Felder eines Store-Eintrags liegen in der APK. Damit ist
der Kreis geschlossen: **Ein Store-Eintrag wird nicht mehr gepflegt, er wird
gebaut.** Von Hand bleiben im Dashboard nur noch Publisher-Name, Release-Kanal,
Bereich und die Gerätekennzeichnung.

**Was das Dashboard beim APK-Upload wo ausliest** (`readApkMetadata` in
`project/solvex/web/src/pages/Apps.jsx`):

| Feld | Quelle in der APK | Wann |
| --- | --- | --- |
| App-Name | `android:label` der `<application>` | nur beim Anlegen |
| Paketkennung | `package` | immer; muss beim Bearbeiten zum Eintrag passen |
| Version, Version Code | `versionName`, `versionCode` | immer, sonst bricht der Upload ab |
| Publisher-ID | `meta-data de.solvex.publisher_id` | nur beim Anlegen, nur ohne Kennung am Konto |
| Kategorie | geraten aus Name und Paketkennung | nur beim Anlegen |
| Changelog | `meta-data de.solvex.changelog`, sonst `assets/changelog.txt` | wenn vorhanden |
| Beschreibung | `meta-data de.solvex.description`, sonst `assets/store-description.txt` | wenn vorhanden |
| Screenshots | `assets/store-screenshots/` | wenn vorhanden |
| Icon | `assets/store-icon.*`, sonst das Launcher-Icon | wenn brauchbar |

**Beschreibung.** Quelle ist der Abschnitt `## Beschreibung` der `UEBERBLICK.md`;
der Gradle-Task `generateDescriptionAsset` schreibt ihn nach
`assets/store-description.txt`. Der Abschnitt endet vor der nächsten
`##`-Überschrift, die Überschrift selbst wandert nicht mit. Anders als beim
Changelog bleiben Leerzeilen erhalten, denn der Store zeigt Fließtext und keine
Punkteliste; umbrochene Zeilen werden dabei je Absatz und je Aufzählungspunkt
wieder zusammengezogen, weil der Store selbst umbricht. `**Fett**`, Links und
Backticks werden entfernt. Das Dashboard
verwirft Texte unter 12 Zeichen, schneidet bei 4000 Zeichen ab und ersetzt damit
den bisherigen Text vollständig. **Maßgeblich ist die Handy-APK** – eine
Watch-APK lässt die Beschreibung unangetastet.

**Icon.** Quelle ist `project/solvex/app/store-icon.png`, quadratisch und mindestens
512 × 512 px; der Gradle-Task `generateStoreIconAsset` legt sie als
`assets/store-icon.png` in die APK. Das Launcher-Icon allein genügt nicht: Es
ist seit Android 8 eine adaptive XML-Ressource, die außerhalb von Android
niemand zeichnen kann. Das Dashboard versucht es trotzdem als Rückfall und
verwirft das Ergebnis, wenn es sich nicht darstellen lässt oder unter 96 px
liegt. Wie bei den Screenshots entscheidet ein SHA-256-Hash (`iconHash` am
Eintrag), ob überhaupt hochgeladen wird; das abgelöste Bild wird erst **nach**
dem Speichern gelöscht.

**Fehlt eines der Assets, passiert nichts** – der bisherige Stand bleibt stehen.
Das ist dieselbe Regel wie bei den Screenshots und aus demselben Grund: Sonst
räumte eine Watch-APK den Eintrag der Handy-App leer.

Bei einer **Watch-APK** zählt nur ein ausdrücklich mitgeliefertes
`assets/store-icon.*`. Deren Launcher-Icon wird nicht übernommen – es ist das
Icon der Uhr-App und nicht das des Eintrags. Der Baustein legt deshalb auch in
Uhr-APKs ein vorhandenes `store-icon.png` des Moduls ab; ohne das könnte eine
reine Watch-App überhaupt kein Icon mitbringen. In `project/solvex/wear/` liegt
bewusst **kein** `store-icon.png`: Der Solvex-Eintrag holt sein Icon aus der
Handy-APK, und die Watch-Fassung soll es nicht bei jedem Upload erneut
überschreiben.

Beschreibung und Changelog kommen dagegen ausschließlich aus der Handy-APK.

Ein von Hand hochgeladenes Icon löscht den `iconHash`, damit die nächste APK es
wieder ersetzen darf. Eine von Hand geänderte Beschreibung hält bis zum nächsten
Upload; dauerhaft geändert wird sie im Überblicksabschnitt `## Beschreibung`.

## Web-Apps im Dashboard

Der Reiter `Web-Apps` verwaltet das Verzeichnis der Solvex-Webanwendungen. Er wird in `project/solvex/web/src/pages/WebApps.jsx` gepflegt, der Formulardialog liegt unter `project/solvex/web/src/pages/webapps/`.

- **Ablage:** Firestore-Collection `webApps`.
- **Besitz:** Jeder Eintrag trägt `ownerUid` und `ownerEmail`. Anlegen darf jeder Admin; **Ändern und Löschen darf jeder Admin**, unabhängig vom ursprünglichen Uploader. Die Besitzerfelder bleiben unverändert. Die Regeln setzen das serverseitig durch.
- **Icons:** Die Cloud Function `refreshWebAppIcons` holt das Icon direkt von der Web-Anwendung. Sie wertet Web-Manifest, `link`-Elemente und den Rückfall `/favicon.ico` aus und bevorzugt die größte angebotene Auflösung. Das Ergebnis liegt im Storage-Ordner `web-app-icons`.
- **Änderungserkennung:** Ein Inhaltshash je Icon verhindert überflüssige Schreibvorgänge. Nur wenn sich das Icon tatsächlich geändert hat, wird ersetzt.
- **Regelmäßiger Abgleich:** `scheduledWebAppIconRefresh` läuft täglich um 04:00 Uhr Europe/Berlin. Im Dashboard löst die Schaltfläche `Icons abgleichen` denselben Lauf sofort aus.
- **Nicht erreichbare Seiten:** Findet der Lauf kein Icon, bleibt das bisherige erhalten. Ein Ausfall der Zielseite löscht also nichts.
- **Statusprüfung:** `checkWebAppStatuses` beschränkt sich auf Hosts, die in `webApps` eingetragen sind.
- **Aufräumlauf:** `cleanupUnusedStorageFiles` fasst `web-app-icons` bewusst nicht an; er prüft nur Dateien, die von `apps` referenziert werden.

## Windows-Katalog und eigene Bereiche

Der Windows-Katalog steht registrierten Solvex-Konten mit eigener
Windows-Bereichsfreischaltung offen.

- Administratoren legen unter **Windows-Bereiche** eigene Bereiche an und wählen vorhandene Nutzer über ihre internen Namen aus. App-Store-Bereiche verleihen keine Windows-Rechte.
- Beim Upload einer ZIP- oder EXE-Datei sind Name, Version, Kategorie und **Sichtbar für** mit einem bestehenden Windows-Bereich Pflicht. Nutzer sehen und laden ausschließlich Anwendungen ihrer Windows-Bereiche. Ohne Zuordnung bleibt der Katalog leer.
- Nur Administratoren dürfen hochladen, bearbeiten, Versionen ersetzen oder löschen. Bestehende unzugeordnete Dateien bleiben für Nutzer gesperrt, bis sie ausdrücklich einem Windows-Bereich zugewiesen werden.
- Einträge bleiben in `windowsApps`, Bereiche liegen in `windowsAreas`. Mitgliedschaften werden separat unter `users/{uid}.windowsAreas` und im Custom Claim `windowsAreas` nachgeführt.
- Dateifreigabe und Katalogänderungen laufen über geprüfte Admin-Callables. Dateien werden über das angemeldete Storage-SDK abgerufen. Vorhandene Firebase-Freigabetokens werden bei einer Zuordnung entzogen; neue Katalogeinträge speichern einen Dateipfad statt eines Freigabelinks.
- Ausführliche Einrichtung, Fehlerbehandlung, Tests und Reihenfolge der Bereitstellung: [WINDOWS](WINDOWS.md).

## Cloud Functions

`project/solvex/firebase/functions/index.js` exportiert diese Functions. Windows-Kataloglogik und Versionsbereinigung liegen in `windowsCatalog.js` und `catalogReleases.js`.

- `acceptUserInvitation`
- `checkWebAppStatuses`
- `createUserInvitation`
- `deleteUserAccount`
- `deleteWindowsAppEntry`
- `deleteWindowsAreaEntry`
- `inspectUserInvitation`
- `listUserInvitations`
- `manageUserInvitation`
- `moveAppFilesOnAreaChange`
- `notifyNewApp`
- `notifyAppUpdate`
- `refreshWebAppIcons`
- `scheduledWebAppIconRefresh`
- `syncAdminClaim`
- `syncAppAreaMembers`
- `syncUserAreas`
- `syncWindowsAreaMembers`
- `saveWindowsAppEntry`
- `saveCatalogAppEntry`
- `cleanupReplacedAppFiles`
- `cleanupReplacedWindowsFiles`
- `retryCatalogFileCleanup`
- `updateAppRatingSummary`

## Einladungen

Das Feld „Name für die Einladung“ ist eine sichtbare Anrede für den Empfänger.
Es ist unabhängig vom ausschließlich für Admins sichtbaren internen Namen.

Beim Erstellen und Erneuern einer Einladung versendet das Backend eine Mail von
`solvex@mail.de` mit Registrierungslink und der aktuellen Handy-APK als
`solvex.apk`. Die APK stammt aus `apkUrl` des Solvex-Store-Eintrags,
niemals aus `wearApkUrl`. Nodemailer ist dafür ausschließlich in den Functions
als SMTP-Client eingebunden. Der Versand verwendet smtp.mail.de mit TLS auf Port
465 (siehe [mail.de-Konfiguration](https://mail.de/en/help/messages/external_e-mail_clients/pop3-imap_settings)).

Vor dem Functions-Deploy das Mailpasswort interaktiv als Firebase-Secret setzen:

```powershell
firebase functions:secrets:set SOLVEX_SMTP_PASSWORD --project solvex-ba8d1
```

Das Passwort gehört in keine versionierte Datei. Das Secret wird
ausschließlich an `createUserInvitation` und `manageUserInvitation` gebunden.
Lokal laufen die
Mailtests ohne Versand mit `npm test --prefix project/solvex/firebase/functions`.

Der Anhang ist auf 20 MiB begrenzt, wird aus dem eigenen öffentlichen
Storage-Ordner `apks/` geladen und für den Download an die geprüfte
Dateigeneration gebunden. Bei fehlender/zu großer APK oder SMTP-Fehler zeigt das
Dashboard ausdrücklich keinen erfolgreichen Versand an. Der erzeugte Link
bleibt zum manuellen Weitergeben verfügbar; über `Erneuern` kann ein neuer
Link mit erneutem Mailversand erstellt werden. Bei erfolgreicher SMTP-Übergabe
ist die Zustellung noch nicht garantiert: Empfänger können APK-Anhänge filtern.
Deshalb enthält die Mail zusätzlich den APK-Downloadlink; der Download auf der
Registrierungsseite bleibt erhalten.

Ein Admin lädt jemanden per E-Mail ein; der Eingeladene legt über den Link sein Konto an und erhält direkt die aktuelle Solvex-APK.

- **Functions:** `createUserInvitation`, `inspectUserInvitation`, `acceptUserInvitation`, `listUserInvitations`, `manageUserInvitation`.
- **Ablage:** Firestore-Collection `invitations`. Gespeichert wird nur der **Hash** des Tokens, nie das Token selbst.
- **Link:** `https://solvex-store.web.app/einladung/<id>#token=<token>`. Das Token steht im URL-Fragment und wird deshalb nicht an den Server übertragen und nicht mitprotokolliert.
- **Gültigkeit:** 1 bis 14 Tage, Standard 7. Abgelaufene oder bereits verwendete Einladungen werden abgewiesen.
- **Zugriff:** Sämtliche Zugriffe laufen über die Functions. Die Collection `invitations` hat bewusst **keine** Client-Regel und ist damit direkt nicht lesbar.
- **Oberfläche:** Der Reiter `Einladungen` ist Admins vorbehalten und in `project/solvex/web/src/pages/Invitations.jsx` gepflegt. Die öffentliche Registrierungsseite liegt in `InvitationAccept.jsx` unter der Route `/einladung/:invitationId` und ist bewusst ohne Anmeldung erreichbar — wer sie öffnet, hat noch kein Konto.
- **Einmalige Anzeige:** Der Einladungslink erscheint nur unmittelbar nach dem Erstellen. In Firestore liegt allein sein Hash; geht er verloren, hilft nur `Erneuern`.
- **Passwort:** mindestens 10 Zeichen. Der Eingeladene vergibt es selbst, ein Admin sieht es nie.
- **Anmeldetoken:** `acceptUserInvitation` liefert zusätzlich einen Anmeldetoken. Er ist eine Zugabe und für die Registrierung nicht erforderlich; schlägt seine Erzeugung fehl, bleibt die Registrierung gültig. Für eine funktionierende Erzeugung benötigt das Dienstkonto die Berechtigung `iam.serviceAccounts.signBlob`.

## Firebase-Fingerabdrücke

Die folgenden Fingerabdrücke gehören zu diesem Android-Projekt und müssen in Firebase Console / Google API Console für das Paket `de.solvex.store` hinterlegt sein. 

Zertifikat: `C=DE, ST=Berlin, L=Berlin, O=Solvex, OU=Android Release, CN=Solvex` (RSA 2048)

- SHA-1 Release: `0B:B1:0D:EE:3F:9A:A8:51:E3:8D:1D:86:76:22:E0:51:25:CB:70:64`
- SHA-256 Release: steht zentral in `project/tools/android-release/certificate.sha256`.

Debug-Builds verwenden den lokalen Debug-Schlüssel; das Release-Zertifikat nutzt nur der signierte Release über `project/gradle/android-release.gradle`.

Fingerabdrücke werden nicht abgeschrieben, sondern gemessen:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\<version>\apksigner.bat" verify --print-certs <pfad-zur.apk>
```

Hinweis: In `google-services.json` stehen SHA-1-Werte nur dann als `certificate_hash`, wenn Firebase dazu passende OAuth-Clients erzeugt hat. Die Datei deshalb nach Änderungen in der Firebase Console neu herunterladen.
