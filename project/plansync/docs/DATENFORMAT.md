# Datenformat

Firestore ist die gemeinsame entfernte Datenquelle von Smartphone-App,
Wear-OS-App, WebApp und Cloud Functions. Dieses Dokument ist der **Vertrag**
zwischen diesen vier Teilen. Wer Felder, Sammlungen oder Dokument-ID-Regeln
ändert, aktualisiert es im selben Pull Request und passt alle betroffenen Teile
gemeinsam an.

Der maschinenlesbare Teil steht in [schichtarten.json](../contracts/schichtarten.json) und
wird von Tests aller drei Seiten geprüft.

## Sammlungen im Überblick

| Pfad | Inhalt | Wer schreibt |
| --- | --- | --- |
| `users/{uid}` | Profil, Sync-Zustand, Push-Token | Eigentümer |
| `groups/{groupId}` | Klammer um eine Sync-Gruppe | Gruppenmitglieder |
| `groups/{groupId}/members/{uid}` | Mitgliedseintrag mit Anzeigename | Mitglied selbst |
| `groups/{groupId}/members/{uid}/schedule/{docId}` | Schichten eines Mitglieds | Mitglied selbst |
| `groups/{groupId}/notification_state/{uid}` | Abstandsbremse für Push | Cloud Functions |
| `sync_codes/{code}` | Offener Kopplungscode für Partner-Sync | Eigentümer |
| `used_sync_codes/{code}` | Verbrauchter Partner-Code | Eigentümer |
| `sync_requests/{uid}` | Offene Partneranfrage | Anfragende und Ziel |
| `notification_batches/{batchId}` | Stapelklammer gegen Doppelmeldungen | Cloud Functions |
| `wear_pairing_codes/{codeHash}` | Wear-Kopplungscode, nur als Hash | Cloud Functions |
| `wear_pairing_attempts/{callerHash}` | Fehlversuche der Wear-Kopplung | Cloud Functions |

Die letzten vier Sammlungen – beide Benachrichtigungssammlungen und beide
Kopplungssammlungen – sind für alle Clients gesperrt; die Regeln stehen in
[firestore.rules](../firebase/firestore.rules).

Sitzungen der Uhr sind daran erkennbar, dass ihr Anmeldetoken den Anspruch
`wear` trägt. Sie dürfen ausschließlich lesen: das eigene Profil und den
Dienstplan der Gruppe. Jeder Schreibzugriff ist für sie gesperrt, weil die
Wear-App nichts nach Firestore schreibt.

## `users/{uid}`

| Feld | Typ | Bedeutung |
| --- | --- | --- |
| `name` | String | Anzeigename |
| `email` | String | Anmeldeadresse |
| `company` | String | `DB Sicherheit`, `B&O Service` oder frei gewählter Firmenname (1–60 Zeichen; die Auswahlnamen sind reserviert) |
| `state` | String | Bundesland für Feiertage |
| `weeklyHours` | Number | Wochenstunden laut Vertrag |
| `workingDaysPerWeek` | Number | Arbeitstage je Woche |
| `vacationDaysAnnual` | Number | Jahresanspruch Urlaub |
| `vacationDaysCarryover` | Number | Resturlaub aus dem Vorjahr |
| `vacationDaysTakenBeforePlanSync` | Number | Vor der Nutzung verbrauchte Tage |
| `themeColor` | String | Farbschema der Oberfläche |
| `isDarkMode` | Boolean oder null | Hell (`false`), Dunkel (`true`) oder Systemeinstellung (`null` bzw. fehlend); von App und Web gemeinsam genutzt |
| `syncGroupId` | String | Gruppe, in der die Schichten liegen |
| `mySyncCode` | String | Eigener Partner-Kopplungscode |
| `homeOffice` | Boolean | Home-Office-Kennzeichen |
| `wearLinked` | Boolean | Uhr gekoppelt |
| `wearLinkedAt` | Timestamp | Zeitpunkt der Kopplung |
| `fcmToken` | String | Push-Token des Geräts |
| `fcmTokenUpdatedAt` | Timestamp | Letzte Aktualisierung des Tokens |

`syncGroupId` fehlt, solange kein Partner gekoppelt ist; dann ist die eigene
`uid` die Gruppenkennung.

## Schichtdokument

Pfad: `groups/{groupId}/members/{uid}/schedule/{docId}`

| Feld | Typ | Bedeutung |
| --- | --- | --- |
| `id` | String | Fachliche Kennung der Schicht |
| `userId` | String | Eigentümer, identisch mit `{uid}` im Pfad |
| `userName` | String | Anzeigename zum Zeitpunkt des Schreibens |
| `company` | String | Unternehmen der Schicht |
| `syncGroupId` | String | Gruppe, identisch mit `{groupId}` im Pfad |
| `type` | String | Schichtart aus [schichtarten.json](../contracts/schichtarten.json) |
| `customLabel` | String | Nur bei `type = CUSTOM` gefüllt |
| `startTimeEpoch` | Number | Beginn in Sekunden seit 1970, lokale Zeitzone |
| `endTimeEpoch` | Number | Ende in Sekunden seit 1970 |
| `breakMinutes` | Number / null | Gespeicherte Pause in Minuten für B&O und eigene Firmen |
| `breakManual` | Boolean / null | Individuelle Pause (`true`) oder automatische Vorbelegung (`false`); fehlt bei älteren Einträgen |
| `note` | String | Freitextnotiz |
| `emergencyDuty` | Boolean | Notdienst zusätzlich zur Schicht |
| `homeOffice` | Boolean | Home Office an diesem Tag |
| `notificationBatchId` | String | Klammer für gemeinsame Push-Meldung |
| `additionalShift` | Boolean | **Nur von der WebApp geschrieben**, siehe unten |

Dokument-ID:

- Normale Schichten: der Tagesschlüssel `JJJJ-MM-TT`. Damit gibt es je Tag
  genau eine Schicht, und ein erneutes Speichern überschreibt sie.
- Schichten mit `type = CUSTOM`: `JJJJ-MM-TT-<id>`, damit mehrere freie
  Einträge und Zusatzschichten am selben Tag nebeneinander bestehen können.

Regeln:

- Ein Dokument wird vollständig oder gar nicht geschrieben.
- Ein Feld wird erst entfernt, wenn keine ausgelieferte App es mehr liest.
- `userId` und `syncGroupId` müssen zum Pfad passen; die Sicherheitsregeln
  erzwingen das beim Schreiben.

## Schichtarten

Die gültigen Werte für `type` stehen in
[schichtarten.json](../contracts/schichtarten.json). Sie erscheinen an drei Stellen im Code
und werden dort jeweils gegen die Datei geprüft:

| Ort | Form |
| --- | --- |
| `core/model/.../Shift.kt` | `enum class ShiftType(val label: String)` |
| `web/src/shift-config.js` | `SHIFT_META` |
| `firebase/functions/schichten.js` | `shiftLabel()` |

`HOME_OFFICE` ist **keine** Schichtart, sondern das Feld `homeOffice`. Die
WebApp führt es nur in ihrer Auswahlgruppe mit.

## Arbeitszeitberechnung

Beide Clients rechnen dieselbe Schicht in Stunden um:

- `Shift.calculateDurationHours(company)` in `:core-model`
- `calculateShiftHours(shift, company, dailyHours)` in
  `web/src/schedule-utils.js`

Verbindlich ist:

- Bei `DB Sicherheit` gibt es keine Pausenabzüge.
- B&O verwendet eine gespeicherte individuelle Pause, falls vorhanden; sonst
  mehr als 9 Stunden Anwesenheit → 45 Minuten, mehr als 6 Stunden → 30 Minuten,
  darunter keine. Eigene Firmen verwenden die gespeicherte Pause (fehlend: 0);
  die Editoren schlagen dieselben 0/30/45-Minuten-Stufen vor.
- `FREE` zählt 0 Stunden.
- Eine über Mitternacht laufende Schicht endet am Folgetag; die Epoch-Werte
  bilden das ab, es wird nicht mit Uhrzeiten gerechnet.

Die gemeinsamen Prüffälle liegen in
[arbeitszeit-faelle.json](../contracts/arbeitszeit-faelle.json) und werden von den Tests
beider Seiten gelesen.

## Bekannte Abweichungen zwischen den Teilen

Diese Punkte sind heute **nicht** einheitlich. Sie sind bewusst dokumentiert
statt stillschweigend angeglichen, weil jede Änderung bestehende Auswertungen
verschiebt und deshalb eine ausdrückliche Entscheidung braucht.

1. **Zusatzschichten.** Die WebApp schreibt `additionalShift` als eigenes Feld
   und wertet nur `additionalShift !== false` als Zusatzschicht. Die App leitet
   die Eigenschaft allein aus `type = CUSTOM` und `company = B&O Service` ab.
   Ein in der WebApp als „Eigener Text" angelegter Eintrag zählt dort nicht als
   Zusatzschicht, in der App aber schon.
2. **Standardzeiten je Schichtart.** `DISPO` hat nur in der WebApp eine
   Vorbelegung (09:00–17:00). Abwesenheiten (`FREE`, `VACATION`, `SICK`)
   speichern beide Clients ganztägig als 00:00–00:00 desselben Tages, ohne Pause
   und ohne `homeOffice`; die WebApp zeigt dafür keine Zeitfelder. Ältere
   Web-Einträge mit 08:00–16:00 bleiben gültig und werden gleich ausgewertet.

Abwesenheitsstunden sind angeglichen: App-Übersicht, Android-PDF und
Web verwenden das gültige Arbeitszeitmodell. Die Watch liest es aus dem eigenen
Firebase-Profil. Der allgemeine `Shift`-Fallback ohne Profil bleibt bei 8 Stunden.

Wer einen dieser Punkte auflöst, hält die Entscheidung in
[ARCHITEKTUR](ARCHITEKTUR.md#entscheidungen) fest und ändert alle betroffenen
Teile gemeinsam.

## Frei benannte Firmen und B&O-Schichten

Andere Firmen speichern ihren tatsächlichen Namen in `company`. Jeder Name außer
`DB Sicherheit` und `B&O Service` nutzt die flexible Schichtauswahl. Ein eigener
`customLabel` darf dort auch Urlaub, Krank, Frei und Berufsschule umbenennen;
`type` bleibt die Grundlage der Auswertung. Reguläre Arbeit verwendet `CUSTOM`.
`breakMinutes` ist eine optionale ganze Zahl: Bei flexiblen Firmen wird sie von
Arbeitszeiten abgezogen (fehlend/null bedeutet 0). Die Pausenregeln der beiden
festen Firmen bleiben erhalten. Die Wear-Brücke übernimmt das Feld ebenfalls.
Zuletzt verwendete Vorlagen werden aus eigenen gespeicherten Schichten gewonnen;
es entsteht keine zusätzliche Sammlung. Beim Firmenwechsel bleiben alte
Schichtdokumente und ihre Pausen erhalten.

Für B&O wird die Beschriftung der
Frühschichten anhand der firmenspezifischen Tabelle in `schichtarten.json`
gewählt, nach Beginn nummeriert: `MORNING_4` heißt Früh (06:00–14:30),
`MORNING_3` Früh 2 (06:30), `MORNING` Früh 3 (07:00), `MORNING_2` Früh 4 (08:00).
Bestehende IDs und Zeiten werden nicht umgeschrieben. DB Sicherheit verwendet
Früh für `MORNING`.

**Unbekannte Schichtarten.** Die App liest Schichten einzeln und überspringt
unbekannte Typen; die Uhr zeigt sie nicht an. Eine neue Schichtart wird trotzdem
in allen drei Code-Stellen und in `schichtarten.json` gemeinsam eingeführt.

## Pausenvorbelegung auf Smartphone und im Browser

Bei B&O und frei benannten Firmen schlägt der Editor bis einschließlich 360 Minuten
Anwesenheit 0 Minuten Pause vor, bei mehr als 360 Minuten 30 Minuten und bei mehr
als 540 Minuten 45 Minuten, auch über Mitternacht. Genau neun Stunden bleiben
bei 30 Minuten. Der Vorschlag kann geändert werden. Eine manuelle Pause folgt weiteren Zeitänderungen nicht;
„Automatisch“ aktiviert wieder die Vorbelegung. `breakManual` (optional Boolean) merkt sich den Modus: false bedeutet automatisch,
true individuell. Fehlt dieses Feld bei einer gespeicherten Pause, wird diese
zum Schutz vorhandener Angaben als individuell übernommen. Beide Editoren speichern den Modus und erhalten ihn beim erneuten Bearbeiten
sowie beim Übernehmen eigener Vorlagen. Abwesenheiten haben kein Pausenfeld.
DB Sicherheit erhält weder dieses Feld noch einen Pausenabzug.

`breakMinutes` gilt auch für B&O; ein expliziter Wert einschließlich 0 hat
Vorrang vor den Berechnungsregeln. Dokumente ohne dieses Feld behalten bis zur
nächsten Bearbeitung die Berechnung nach Anwesenheit. Die WebApp berücksichtigt
explizite B&O-Pausen und erhält sie beim Überschreiben. Die Wear-Übertragung
transportiert das Feld unverändert.

## Eigene Arbeitszeitmodelle und Logos

`users/{uid}.workTimeRules` ist eine chronologisch sortierte Liste mit maximal 120 Einträgen. Neue Einträge werden in einer Transaktion eingefügt; gleiche Gültigkeitsmonate werden bewusst ersetzt. Ohne Liste wird das Monatssoll ebenfalls aus Wochenstunden und Kalenderjahr berechnet. Beim ersten Wechsel wird ein `LEGACY`-Eintrag ab `0001-01` mit den bisherigen Wochenstunden, Arbeitstagen und der Firma gesichert. Neue Modelle dürfen frühestens im aktuellen Monat beginnen. Das gilt auch für B&O und DB.

| Feld je Modell | Bedeutung |
|---|---|
| `effectiveFrom` | Monat `JJJJ-MM` |
| `company` | Firmenname zum Zeitpunkt der Vereinbarung |
| `mode` | `LEGACY`, `WEEKLY` oder `MONTHLY` |
| `weeklyHours` | Wochenstunden, größer 0 bis 168 |
| `workingDays` | unterschiedliche ISO-Wochentage 1 (Montag) bis 7 (Sonntag) |
| `monthlyHours` | festes Monatssoll, größer 0 bis 744 |
| `absenceHours` | Tagesstunden bei festem Monatssoll, größer 0 bis 24 |
| `state` | vollständiger deutscher Bundeslandname |
| `holidaysReduceTarget` | Feiertage werden bei `WEEKLY` aus den Solltagen herausgerechnet |
| `regionalHolidays` | bewusste lokale Auswahl: `CORPUS`, `ASSUMPTION`, `AUGSBURG` |

Bei `WEEKLY` sind alle ausgewählten Arbeitstage gleich lang: Wochenstunden / Zahl der Wochentage. Das Monatssoll wird gleichmäßig aus der Wochenarbeitszeit abgeleitet: `Wochenstunden × Tage des Kalenderjahres / 7 / 12`. Es beträgt damit in jedem Monat eines normalen Jahres `Wochenstunden × 365 / 84`, in einem Schaltjahr `Wochenstunden × 366 / 84`. Ein nicht ausgewählter oder als arbeitsfrei behandelter Feiertag bekommt bei Abwesenheit 0 Stunden und kostet keinen Urlaubstag. Bei `MONTHLY` bleibt das Monatssoll unabhängig vom Kalender konstant; jede ausdrücklich eingetragene Abwesenheit erhält `absenceHours`. Nutzer tragen in diesem Modell Abwesenheiten nur für vorgesehene Dienste ein. Bereits gespeicherte Arbeitszeiten und manuelle Pausen werden nicht verändert. Urlaub wird je Nutzer und Datum einmal gezählt. Kontingente beziehen sich weiterhin auf ganze Tage und den eingestellten Jahresanspruch, nicht auf eine automatische arbeitsrechtliche Anspruchsermittlung.

`users/{uid}.companyLogo` enthält eine PNG-Data-URI oder eine leere Zeichenfolge. Die Clients dekodieren das ausgewählte Bild, verkleinern es auf maximal 256 × 256 Pixel unter Wahrung des Seitenverhältnisses und kodieren es neu als PNG. Eingabedateien sind auf 10 MB begrenzt, der gespeicherte String auf 240.000 Zeichen. Es entsteht kein öffentlicher Downloadlink. Es gelten die Profilrechte: eigene Schreibzugriffe, Lesen durch den Eigentümer und berechtigte Gruppenmitglieder, Wear nur lesend. Clients ohne Unterstützung ignorieren die Felder.

Die Cloud Functions berechnen keine Soll- oder Urlaubsstunden. Die Watch bleibt direkt mit Firebase verbunden. Lokale Feiertagsausnahmen werden nicht aus dem Bundesland geraten. Referenz für die Feiertagszuordnung: [Deutsche Bundesbank, Feiertage 2026](https://www.bundesbank.de/resource/blob/749314/05f64c15196c20776ae7c22a2739b03c/mL/feiertage-in-deutschland-1-data.pdf).
