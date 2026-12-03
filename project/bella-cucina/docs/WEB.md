# Web-Teil von Bella Cucina

WebApp und Import-Endpunkt. Beide gehören zum selben Produkt wie die Android-App
unter [`app/`](../app) und nutzen dasselbe Firebase-Projekt.

## Erreichbar unter

- **WebApp:** https://rezeptapp-37253.web.app (Firebase Hosting, kostenloser Spark-Plan)
- **Import-Endpunkt:** https://bella-cucina-import.benjamin-alexander-klewer.workers.dev

Lokal läuft die WebApp mit `npm run dev` unter http://localhost:5173 – diese
Adresse ist im Worker ebenfalls für CORS freigegeben.

## Bestandteile

- **`web/worker/`** – Import-Endpunkt. Erkennt Rezepte aus PDF, Foto oder Text
  und gibt sie strukturiert zurück.
- **`web/frontend/`** – WebApp mit Anmeldung, Rezeptliste, Reiter „Rezepte
  hinzufügen", Kochmodus, Favoriten und Korbi-Übergabe. Eine eigene
  Einkaufsliste gibt es nicht; Korbi muss den Empfänger aus
  [dem Übergabevertrag](KORBI-UEBERGABE.md) implementieren.
- **`web/shared/`** – Rezeptschema und Prüfregeln, von Worker und Frontend genutzt.

Die Android-App ruft denselben Endpunkt auf, sodass Rezepte auch per Foto am Handy
erfasst werden können.

## Voraussetzungen

- Node.js 24
- Ein Cloudflare-Konto (kostenloses Kontingent, keine Zahlungsdaten nötig)
- Zugriff auf das Firebase-Projekt der App
- Ein Anthropic-API-Schlüssel für die Rezepterkennung

## Import-Endpunkt einrichten

```powershell
cd project\bella-cucina\web\worker
npm ci
```

Secrets setzen – sie landen bei Cloudflare, nicht im Repository:

```powershell
npx wrangler secret put ANTHROPIC_API_KEY
npx wrangler secret put ERLAUBTE_UIDS
```

`ERLAUBTE_UIDS` ist eine kommagetrennte Liste der Firebase-uids, die importieren
dürfen. Eine leere Liste erlaubt niemanden – das ist Absicht, damit eine fehlende
Konfiguration den Endpunkt nicht versehentlich für alle öffnet. Die eigene uid
steht in der Firebase Console unter *Authentication → Users*.

Öffentliche Konfiguration steht in [`web/worker/wrangler.toml`](../web/worker/wrangler.toml):
die Firebase-Projekt-ID und die für CORS erlaubten Herkünfte der WebApp.

### Lokal entwickeln

```powershell
cd project\bella-cucina\web\worker
Copy-Item .dev.vars.example .dev.vars   # einmalig, dann Werte eintragen
npm run dev
```

`.dev.vars` ist ignoriert und darf den echten Schlüssel enthalten.

### Veröffentlichen

Endpunkt:

```powershell
cd project\bella-cucina\web\worker
npm run typecheck
npm run deploy
```

WebApp, aus der Repository-Wurzel:

```powershell
npm --prefix project/bella-cucina/web/frontend run build
firebase deploy --config project/bella-cucina/firebase.json --only hosting --project rezeptapp-37253
```

Die gebaute Fassung liegt unter `build/bella-cucina/web/`;
`project/bella-cucina/firebase.json` verweist darauf.

## Die Schnittstelle

```http
POST /import
Authorization: Bearer <Firebase-ID-Token>
Content-Type: application/json

{ "typ": "pdf" | "bild" | "text", "inhalt": "<Base64 oder Rohtext>", "medientyp": "image/jpeg" }
```

`medientyp` ist nur bei `typ: "bild"` nötig. Erlaubt sind JPEG, PNG, GIF und WebP.

Antwort bei Erfolg:

```json
{
  "rezept": { "name": "Lasagne al forno", "kategorien": ["pasta"], "...": "..." },
  "pruefung": { "gueltig": true, "fehler": [], "warnungen": [] },
  "verbrauch": { "eingabeTokens": 4210, "ausgabeTokens": 1180 }
}
```

`pruefung` meldet, was das Schema nicht erzwingen kann – etwa eine
Schritt-Zutaten-Zuordnung, die nicht zur Schrittanzahl passt. `warnungen` sind
Hinweise für das Prüfformular, keine Fehler.

Statuscodes: `400` fehlerhafte Anfrage, `401` Token fehlt oder ist ungültig, `403`
Konto darf nicht importieren, `422` Vorlage nicht verwertbar, `502` Erkennung
fehlgeschlagen.

## Wichtig: der Endpunkt schreibt nicht

Er gibt das Rezept nur zurück. Geschrieben wird erst, nachdem ein Mensch das
Ergebnis im Formular geprüft hat. Das ist keine Formalität: die Android-App löscht
beim Sync lokale Rezepte, die in Firestore fehlen – ein halb geschriebenes Rezept
verschwindet daher auf allen Geräten wieder.

Ebenso vergibt der Endpunkt keine Rezept-ID. Die entsteht beim Schreiben als
`max(id) + 1` in einer Firestore-Transaktion.

## Kosten

Die Rezepterkennung kostet pro Import wenige Cent und ist die einzige laufende
Ausgabe des Projekts. Cloudflare Workers und Firebase bleiben in ihren kostenlosen
Kontingenten. Die verbindlichen Grenzen – kein automatischer Import, kein Aufruf
in Schleifen, Prüfung vor jedem Speichern – stehen in [agent-rules.json](../../../agent-rules.json)
im Regelbereich `project/bella-cucina/web`.

`verbrauch` in jeder Antwort macht den Aufwand je Import sichtbar.

## Datenformat

Das Firestore-Schema ist in [DATENFORMAT](DATENFORMAT.md) dokumentiert und gilt
für App, WebApp und Importwerkzeug.
[`web/shared/rezept-schema.ts`](../web/shared/rezept-schema.ts) ist die ausführbare
Fassung: Schema, Standardkategorien und Prüfregeln.

`STANDARD_KATEGORIEN` muss mit `StandardKategorien` in
[Constants.kt](../app/src/main/java/de/solvex/bellacucina/data/Constants.kt)
übereinstimmen. Änderungen immer auf beiden Seiten.

## Offline und Portionswahl

Die öffentliche Sammlung ist ohne Anmeldung lesbar. Rezepttexte werden in IndexedDB gespeichert und bei bestätigten Serveränderungen aktualisiert oder gelöscht. Solange kein lokales Bild vorliegt, zeigt die WebApp die `imageUrl` direkt an. „Bilder offline speichern / aktualisieren“ lädt fehlende oder geänderte Bilder bewusst herunter; idealerweise im WLAN. Gespeicherte Bilder haben beim Anzeigen Vorrang und brauchen kein Netz. Ein Service Worker hält die Anwendungshülle für erneutes Offline-Öffnen bereit. Der Browser entscheidet über dauerhafte Speicherung; Löschen der Website-Daten entfernt die lokale Kopie.

Plus und Minus ändern Mengen für Zutaten, Schritt-Zutaten, Kochmodus und Korbi. Freie Anweisungstexte bleiben unverändert. `npm run build` prüft Typen und Tests einschließlich IndexedDB mit fake-indexeddb.

Für das Einlesen neuerer Firebase-Bilder benötigt der Bucket die CORS-Konfiguration aus `firebase/storage-cors.json`; das Anwenden steht in [FIREBASE](FIREBASE.md).
