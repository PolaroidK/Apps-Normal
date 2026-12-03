# Gemeinsames Datenformat (Firestore)

Dieses Dokument beschreibt das Firestore-Schema, das Bella Cucina liest und
schreibt. Es ist der verbindliche Vertrag zwischen drei Teilen, die dasselbe
Firebase-Projekt nutzen: der Android-App unter [`project/bella-cucina/app/`](../app), der
WebApp samt Import-Endpunkt unter [`project/bella-cucina/web/`](../web) und dem Importwerkzeug unter
[`project/bella-cucina/tools/`](../tools).

Dieses Schema ist zugleich das Ausgabeformat, das der Import-Endpunkt bei der
Rezepterkennung erzwingt. Die erlaubten Kategorien werden dort als feste
Wertemenge hinterlegt.

Änderungen am Schema betreffen immer beide Seiten. Ein Feld wird erst entfernt,
wenn keine ausgelieferte App es mehr liest.

Alle Angaben sind aus dem Produktionscode abgeleitet:
[RezeptSync.kt](../app/src/main/java/de/solvex/bellacucina/data/cloud/RezeptSync.kt) und
[PersoenlicheDatenSync.kt](../app/src/main/java/de/solvex/bellacucina/data/cloud/PersoenlicheDatenSync.kt).

## Authentifizierung

Firebase Auth mit E-Mail und Passwort. Die `uid` des angemeldeten Kontos ist der
Schlüssel für alle persönlichen Daten.

## `rezepte/{dokumentId}`

Die zentrale, für alle Konten lesbare Rezeptsammlung. Die Dokument-ID ist frei;
maßgeblich ist das Feld `id`.

| Feld | Typ | Pflicht | Bedeutung |
| --- | --- | --- | --- |
| `id` | number | **ja** | Fachliche Rezept-ID, ganzzahlig. Dokumente ohne `id` werden von der App **stillschweigend übersprungen**. |
| `name` | string | ja | Rezeptname. Fehlt er, zeigt die App `Unbenannt`. |
| `kategorien` | array&lt;string&gt; | ja | Kleingeschrieben, nur Werte aus der erlaubten Liste (siehe unten). |
| `portionen` | number | nein | Ganzzahl, Standardwert `1`. |
| `zeit` | string | nein | Freitext, z. B. `90 min`. |
| `schwierigkeit` | string | nein | Freitext, z. B. `mittel`. |
| `zutaten` | array&lt;string&gt; | siehe unten | Flache Zutatenliste, eine Zeile je Zutat. |
| `zutatenGruppiert` | array&lt;map&gt; | siehe unten | Gruppierte Zutaten, **hat Vorrang** vor `zutaten`. |
| `zubereitung` | array&lt;string&gt; | ja | Ein Eintrag je Schritt. |
| `zubereitungZutaten` | array | nein | Zutaten je Schritt, siehe unten. |
| `tipps` | string | nein | Freitext. |
| `imageUrl` | string | nein | URL des Rezeptbilds. |
| `foto` | Blob | nein | Eingebettetes Bild als Firestore-Blob. Für neue Rezepte ist `imageUrl` vorzuziehen. |

### Zutaten: beide Felder werden geschrieben

Beim **Lesen** gilt: ist `zutatenGruppiert` vorhanden und nicht leer, ignoriert die
App `zutaten` vollständig.

Beim **Schreiben** gilt trotzdem: der Bestand führt **beide** Felder – die Gruppen
in `zutatenGruppiert` und dieselben Zutaten flach in `zutaten`. Ein Rezept nur mit
`zutatenGruppiert` würde in der App korrekt angezeigt, wäre aber das einzige ohne
`zutaten`. Wer schreibt, setzt deshalb beide; die flache Liste ist die
Aneinanderreihung aller Gruppen in ihrer Reihenfolge.

Format der Gruppen:

```json
"zutatenGruppiert": [
  { "gruppe": "Für die Béchamel", "zutaten": ["500 ml Milch", "40 g Butter"] },
  { "gruppe": "", "zutaten": ["Salz", "Pfeffer"] }
]
```

Die App bildet das intern auf eine flache Liste ab und setzt vor jeden nicht
leeren Gruppennamen den Marker `[[GRUPPE]] `:

```text
[[GRUPPE]] Für die Béchamel
500 ml Milch
40 g Butter
Salz
Pfeffer
```

Eine leere oder fehlende `gruppe` erzeugt keinen Marker. Der Marker `[[GRUPPE]] `
darf in `zutaten` nicht als Nutzertext vorkommen.

### `zubereitungZutaten`

Ordnet jedem Zubereitungsschritt die darin verwendeten Zutaten zu – Grundlage der
Hervorhebung im Kochmodus.

Der Bestand verwendet durchgängig die **Objektform**, und die schreibt auch, wer
neue Rezepte anlegt:

```json
"zubereitungZutaten": [
  { "zutaten": ["400 g Spaghetti", "1/2 TL Salz"] },
  { "zutaten": ["1 Handvoll Frische Petersilie"] },
  { "zutaten": [] }
]
```

Die App liest zusätzlich die verschachtelte Array-Form, die im Bestand aber nicht
vorkommt:

```json
"zubereitungZutaten": [["400 g Spaghetti"], [], ["100 ml Sahne"]]
```

Die App normalisiert die Länge auf die Anzahl der Schritte in `zubereitung`:
überzählige Einträge werden abgeschnitten, fehlende mit leeren Listen aufgefüllt.
Die Reihenfolge muss also exakt der von `zubereitung` entsprechen. Die Einträge
sind Zutatentexte, keine Indizes.

### Erlaubte Kategorien

Hier gibt es zwei Ebenen, die leicht verwechselt werden:

**Die Filterliste** in
[Constants.kt](../app/src/main/java/de/solvex/bellacucina/data/Constants.kt) ist
**kleingeschrieben**, und die App prüft damit über
`it.lowercase() in ErlaubteKategorien`:

`airfryer`, `aufläufe`, `beilagen`, `dessert`, `dessert / süßspeisen`, `fleisch`,
`frühstück`, `gebäck`, `gebäck / kuchen`, `glutenfrei`, `marinaden`, `marmelade`,
`pasta`, `salate`, `sandwich`, `sandwiches / toast`, `saucen`, `suppen`,
`suppen / eintöpfe`, `thermomix`, `mocktails`, `cocktails`

**Gespeichert und angezeigt** wird dagegen **Title Case in der Kurzform**, wie
sie im Firestore-Bestand vorkommt. Die Standardkategorien stehen gleichlautend als
`StandardKategorien` in `Constants.kt` und als `STANDARD_KATEGORIEN` in
[`web/shared/rezept-schema.ts`](../web/shared/rezept-schema.ts):

`Airfryer`, `Aufläufe`, `Beilagen`, `Dessert`, `Fleisch`, `Frühstück`, `Gebäck`,
`Glutenfrei`, `Marinaden`, `Marmelade`, `Mocktails`, `Pasta`, `Salate`,
`Sandwich`, `Saucen`, `Suppen`, `Thermomix`

Anders als die übrigen Kategorien beschreibt `Glutenfrei` keine Speiseart, sondern eine
Eigenschaft – ein Rezept trägt sie **zusätzlich** zu seiner Art, etwa
`["Gebäck", "Glutenfrei"]`.

> ⚠️ Zwei Fallen:
>
> 1. Eine **kleingeschriebene** Kategorie wird vom Filter akzeptiert, erscheint in
>    der Kategorieübersicht aber als zweiter Eintrag neben der bestehenden – die
>    Übersicht listet die gespeicherten Werte, wie sie sind.
> 2. Die Filterliste enthält auch **Langformen** (`gebäck / kuchen`,
>    `dessert / süßspeisen`, `sandwiches / toast`, `suppen / eintöpfe`). Die stammen
>    aus der alten, gebündelten SQLite-Datenbank und aus den Erfassungsvorlagen, in
>    denen sie noch stehen. Im Bestand kommen sie **nicht** vor. Wer eine Langform
>    schreibt, erzeugt eine zweite Kategorie neben der gelebten.
>
> `Cocktails` steht in der Filterliste und in der Erfassungsvorlage, ist im Bestand
> aber noch nicht verwendet.

Am robustesten liest ein schreibender Client die vorhandenen Kategorien aus
Firestore und lässt nur diese zur Auswahl zu, statt eine Liste fest zu verdrahten.
Genau das tut der Import-Endpunkt über das Feld `bekannteKategorien`.

Neue Kategorien werden in allen Teilen gemeinsam eingeführt.

### Schreibweisen der übrigen Felder

Aus dem Firestore-Bestand ausgelesen:

| Feld | Beobachtete Schreibweise |
| --- | --- |
| `schwierigkeit` | `Einfach` (59×), `Mittel` (3×). `Schwer` ist vorgesehen, kommt nicht vor. |
| `zeit` | `30 Min.`, `5 Min.`, `1 Std.`, `2 Std. 15 Min.` – Einheit groß und mit Punkt. Freitext, nur zur Anzeige. (Die alte SQLite hatte noch `50 min.` und `6 std`.) |
| `zutaten` | Menge, Einheit und Name in einem Text: `400 g Spaghetti`, `1/2 TL Salz`, `2 Zweige Frischer Thymian`. Ohne Menge nur die Zutat: `Salz und Pfeffer`. Ohne Einheit: `1 Mittelgroßes Ei`. Brüche als Text: `1/2`. |
| Einheiten | gemischt: `g`, `ml`, `kg`, `cl` klein; `EL`, `TL`, `Prise`, `Zehen`, `Zweige`, `Handvoll`, `Becher`, `Päckchen`, `Stück` groß |
| Dokument-ID | die Rezept-ID als Text: Rezept mit `id: 11` liegt unter `rezepte/11`. IDs sind derzeit 1–62 ohne Lücken. |

## `users/{uid}`

| Feld | Typ | Bedeutung |
| --- | --- | --- |
| `name` | string | Anzeigename, für „Von …" an Einkaufslisten-Artikeln. |
| `email` | string | E-Mail des Kontos. |
| `haushaltId` | string | ID des Haushalts. Ohne Haushalt gleich der eigenen `uid`. |

## `users/{uid}/bellaCucina/personalData`

Vollsicherung der persönlichen Daten, wird als Ganzes geschrieben und gelesen.

```json
{
  "favoriten": [{ "rezeptId": 42, "addedBy": "name@example.com" }],
  "einkaufsliste": [
    {
      "name": "Mozzarella",
      "menge": "2",
      "einheit": "stück",
      "erledigt": false,
      "rezeptId": 42,
      "addedBy": "name@example.com"
    }
  ]
}
```

## Historische Einkaufsliste (nur Altclients)

Der Pfad hängt vom Haushalt ab:

- mit Haushalt: `haushalte/{haushaltId}/einkaufsliste/{dokumentId}`
- ohne Haushalt: `users/{uid}/einkaufsliste/{dokumentId}`

Felder je Dokument: `name`, `menge`, `einheit` (alle string), `erledigt`
(boolean), `rezeptId` (number, `-1` für manuell angelegte Artikel), `addedBy`
(string, E-Mail).

### Historische Dokument-ID

Die ID ist fachlich bedeutsam: sie führt gleiche Artikel zusammen, statt sie zu
duplizieren.

```text
{rezeptId}_{normalisierterName}_{normalisierteEinheit}
```

Die Normalisierung entspricht `smartNorm()` aus
[TextExtensions.kt](../app/src/main/java/de/solvex/bellacucina/util/TextExtensions.kt):
in Kleinbuchstaben umwandeln, dann `ü`→`ue`, `ä`→`ae`, `ö`→`oe`, `ß`→`ss`
ersetzen und schließlich alle Zeichen entfernen, die keine Buchstaben oder
Ziffern sind. Reihenfolge beachten – die Umlautersetzung erfolgt **nach** dem
Kleinschreiben und **vor** dem Filtern.

Beispiel: `42`, `Crème fraîche`, `Becher` ergibt
`42_cremefraiche_becher`.

Wer diese Regel anders umsetzt, erzeugt für denselben Artikel ein zweites
Dokument. Eine gemeinsame, getestete Implementierung ist deshalb Pflicht.

## `sync_codes/{code}` für gemeinsame Favoriten

Sechsstellige Einmal-Codes für das Haushalt-Pairing gemeinsamer Favoriten.
Beim neuen Beitritt werden `haushaltId` und `haushaltCode` im eigenen Profil
gesetzt und der Code in derselben Transaktion gelöscht. Die Regeln prüfen
die Zielzuordnung, das Alter (höchstens 15 Minuten) und den atomaren Verbrauch.

| Feld | Typ | Bedeutung |
| --- | --- | --- |
| `code` | string | Der Code selbst, gleich der Dokument-ID. |
| `haushaltId` | string | Haushalt, dem beigetreten wird. |
| `createdBy` | string | `uid` des Erstellers. |
| `createdAt` | Timestamp | Erstellungszeit. |

Beim Beitritt setzt die App `haushaltId` beim beitretenden Konto und **löscht das
Code-Dokument**. Codes sind Einmal-Codes.

## Hinweise für schreibende Clients

- Wer nach `rezepte` schreibt, vergibt `id` selbst und muss Kollisionen mit
  bestehenden Rezept-IDs ausschließen: `max(id) + 1` in einer
  Firestore-Transaktion. Die Rezepterkennung darf die ID niemals raten.
- Die Android-App löscht beim Sync lokale Rezepte, die in `rezepte` fehlen.
  Ein unvollständig geschriebenes Rezept verschwindet daher auf den Geräten
  wieder – vollständig oder gar nicht schreiben.
- **Bilder liegen in Firebase Storage, `imageUrl` verweist darauf.** Im Altbestand
  haben die Rezepte ein `imageUrl` und **kein** `foto`-Feld. Das Namensschema ist

  ```text
  https://storage.googleapis.com/rezeptapp-37253.firebasestorage.app/rezept_bilder/rezept_<id>_<hash>.webp
  ```

  also Ordner `rezept_bilder/`, Dateiname aus Rezept-ID und einem Hash, Format
  WebP.

  **Diese URL-Form ist für neue Bilder nicht reproduzierbar.** Sie funktioniert,
  weil das alte Python-Skript jedes Objekt beim Upload einzeln öffentlich
  freigegeben hat (`make_public()`); der Bucket selbst ist **nicht** öffentlich.
  Das Browser-SDK kann keine Objekt-ACLs setzen. Neue Uploads referenzieren das
  Bild deshalb über `getDownloadURL()`:

  ```text
  https://firebasestorage.googleapis.com/v0/b/<bucket>/o/rezept_bilder%2F<datei>?alt=media&token=<uuid>
  ```

  Für die App ist das gleichwertig – sie lädt `imageUrl` einfach per Coil, ohne die
  Form zu prüfen. Im Bestand entstehen dadurch zwei URL-Formen; das ist bewusst in
  Kauf genommen, weil die Alternative ein serverseitiger Upload mit
  Admin-Zugangsdaten wäre.

  Die App liest zwar auch ein `foto`-Blob (`RecipeSyncManager` wertet beide Felder
  aus) – das stammt aus der Zeit der gebündelten SQLite-Datenbank, in der die
  Bilder per Dateinamen-Abgleich als Blob eingetragen wurden. In Firestore kommt
  diese Form nicht vor und sollte für neue Rezepte nicht verwendet werden:
  Firestore begrenzt das ganze Dokument auf 1 MiB.

  Der Import-Endpunkt liefert **kein** Bild. Das hängt der Client an, nachdem das
  Rezept geprüft ist.
- Firestore-Regeln müssen den schreibenden Zugriff auf `rezepte` für das
  verwendete Konto ausdrücklich erlauben, bevor der Import funktioniert. Sie
  sollten so eng gefasst sein, dass nur berechtigte Konten schreiben können.

## Korbi-Übergabe und Ende der internen Einkaufsliste

Android und Web lesen und schreiben keine Einkaufslisten mehr. Die obigen
Einkaufsfelder und Haushaltspfade dokumentieren ausschließlich den Altbestand.
Neue Favoritensicherungen schreiben nur `favoriten` mit `merge`, damit vorhandene
Alt-Felder erhalten bleiben. Tabellen, Dokumente und Regeln für Altclients werden
nicht automatisch gelöscht. Die externen Zutatenübergaben sind unabhängig von
Firebase und in [KORBI-UEBERGABE](KORBI-UEBERGABE.md) beschrieben.

## Gemeinsame Favoriten

`haushalte/{haushaltId}/bellaCucina/favoriten` enthält das Array `favoriten`
mit `rezeptId` und optional `addedBy`, entsprechend dem persönlichen Format.
Einladende initialisieren die gemeinsame Auswahl einmal aus ihrer persönlichen
Auswahl. Beitretende wechseln auf diese Auswahl; ihre privaten Favoriten werden
nicht hineinkopiert und bleiben für ein späteres Trennen erhalten.
Android und Web bearbeiten jeweils nur eine Rezept-ID in einer Transaktion,
damit parallele Änderungen verschiedener Rezepte erhalten bleiben.

Für die Auslieferung zuerst die geprüften neuen Firestore-Regeln veröffentlichen,
danach die Clients. Kein Backfill ist nötig: neue Profile dürfen ohne
`haushaltId` bleiben. Bestehende Partner-Verbindungen können einen noch nicht
initialisierten Favoritenbestand haben; der ursprüngliche Einladende aktiviert
ihre gemeinsame Auswahl durch „Partner einladen“ in der aktualisierten App.
Alte Beitritts-Clients ohne atomaren Codeverbrauch benötigen ein Update.
