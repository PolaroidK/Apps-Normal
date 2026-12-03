# Übermittlung von Bella Cucina an Korbi

Übergabevertrag Version 1

## Auftrag an Korbi

Bella Cucina entfernt seine eigene Einkaufsliste aus Android und Web. Das Plus
neben einer Zutat bleibt und übergibt diese Zutat an Korbi. Im Web gibt es
zusätzlich „Alle Zutaten an Korbi“. Korbi führt die Einkaufsliste, verarbeitet
Mengen und Einheiten, verwaltet Haushalte und synchronisiert seine eigenen Daten.

Die sendende Seite ist in Bella Cucina vorbereitet. Eine Korbi-Implementierung
dieses Vertrags ist noch erforderlich; eine fertige Verbindung zu einer
veröffentlichten Korbi-Version ist damit noch nicht nachgewiesen. Eine Paket-ID,
HTTPS-Domain oder ein Korbi-Backend werden nicht vorausgesetzt oder erfunden.

## Ein Datenformat für alle Eingangswege

JSON in UTF-8, Schema `com.yvesproductivity.korbi.ingredients`, ganzzahlige Version `1`.
Beispiel einer einzelnen Zutatenübergabe:

```json
{
  "schema": "com.yvesproductivity.korbi.ingredients",
  "version": 1,
  "requestId": "12345678-1234-4234-8234-123456789abc",
  "source": {
    "app": "de.solvex.bellacucina",
    "platform": "android"
  },
  "recipe": {
    "id": "42",
    "name": "Gemüseauflauf",
    "yieldCount": 4,
    "yieldUnit": "Portionen"
  },
  "items": [
    { "text": "½ Bund Petersilie" }
  ]
}
```

- `requestId`: neue UUID je bewusster Übergabe. Korbi MUSS sie zusammen mit dem
  Import atomar speichern und bei erneuter Zustellung derselben Kennung keine
  weiteren Mengen addieren. Derselbe Schlüssel mit anderem Inhalt wird abgelehnt.
  Ein erneuter bewusster Plus-Klick erzeugt eine neue Kennung und darf erneut
  hinzufügen.
- `source.platform`: `android` oder `web`. `source.app` ist eine Herkunftsangabe,
  kein Authentifizierungsnachweis; auch externe Aufrufer können diesen Text setzen.
- `recipe.id`: Zeichenkette, nur zusammen mit `source.app` eindeutig. Kein
  Firestore-Zugriff nötig. `name` ist zur Anzeige und Zuordnung gedacht.
- `yieldCount` und `yieldUnit`: Ausbeute des Originalrezepts, z. B. 4 Portionen,
  12 Stücke oder 3 Gläser. **Kein Multiplikationsfaktor:** Die Zutatenmengen gelten
  bereits für diese Ausbeute und dürfen nicht nochmals damit multipliziert werden.
- `items`: 1 bis 200 Zutaten, Reihenfolge und doppelte Zeilen bleiben erhalten.
  Jede Zutat enthält den vollständigen Originaltext inklusive Menge und Einheit.
  Gruppenüberschriften (`[[GRUPPE]]`) und leere Zeilen werden nicht gesendet.
- `text` bleibt unverändert. Beispiele: `500 g Mehl`, `1,5 l Milch`, `2 Bio Eier`,
  `½ Bund Petersilie`, `Salz nach Geschmack`. Korbi SOLL Mengen und Einheiten
  erkennen; unklare Angaben als Originaltext anbieten und korrigierbar halten.
  Niemals eine nicht erkannte Menge still auf 0 setzen oder die Zutat verwerfen.
- Maximal 65.536 Bytes für das JSON. Unbekannte Zusatzfelder dürfen ignoriert
  werden, unbekannte Schema-Versionen müssen verständlich abgelehnt werden.
- Es werden keine Kontokennung, E-Mail, Tokens, Haushalts-ID, Bilder oder Notizen
  übertragen. Korbi verwendet seine eigene Anmeldung und Zielauswahl.

## Android: direkte Übergabe über Intent

Bella Cucina startet den Import über AndroidX Activity Result:

| Bestandteil | Exakter Wert |
| --- | --- |
| Action | `com.yvesproductivity.korbi.action.IMPORT_INGREDIENTS` |
| MIME-Typ | `application/vnd.com.yvesproductivity.korbi.ingredients+json` |
| String-Extra mit JSON | `com.yvesproductivity.korbi.extra.PAYLOAD` |

Korbi braucht eine exportierte Activity mit diesem Filter. `.IngredientImportActivity`
ist ein Beispiel-Klassenname **innerhalb Korbis**, keine Vorgabe seiner Paketkennung.

```xml
<activity
    android:name=".IngredientImportActivity"
    android:exported="true">
    <intent-filter>
        <action android:name="com.yvesproductivity.korbi.action.IMPORT_INGREDIENTS" />
        <category android:name="android.intent.category.DEFAULT" />
        <data android:mimeType="application/vnd.com.yvesproductivity.korbi.ingredients+json" />
    </intent-filter>
    <intent-filter>
        <action android:name="android.intent.action.VIEW" />
        <category android:name="android.intent.category.DEFAULT" />
        <category android:name="android.intent.category.BROWSABLE" />
        <data android:scheme="korbi" android:host="import" />
    </intent-filter>
</activity>
```

Die Activity darf nicht `noHistory` sein. Eine normale Activity ohne speziellen
Launch-Modus vereinfacht die Rückgabe. Falls Korbi `onNewIntent` verwendet, müssen
auch dort neue Übergaben verarbeitet und doppelte Kennungen erkannt werden.

Korbi liest das Extra, validiert alles und öffnet seine Import-/Zielauswahl.
Eine nötige Anmeldung darf die Übergabe nicht verlieren. Nach erfolgreichem,
dauerhaftem Speichern aller Zutaten liefert Korbi zurück:

```kotlin
setResult(Activity.RESULT_OK, Intent().apply {
    putExtra("com.yvesproductivity.korbi.extra.STATUS", "imported")
    putExtra("com.yvesproductivity.korbi.extra.REQUEST_ID", requestId)
})
finish()
```

Bei einer bereits erfolgreich verarbeiteten identischen Kennung darf Korbi
ebenfalls diese Bestätigung liefern, ohne erneut zu schreiben. Ein bloßes Öffnen
der Activity ist **kein** erfolgreicher Import. Teilimporte vermeiden: alle
Zutaten und die Kennung in einer Transaktion speichern. Bei Abbruch
`RESULT_CANCELED` zurückgeben; bei Fehlern in Korbi eine verständliche Meldung
zeigen und keinen erfolgreichen Import bestätigen.

Bella bestätigt Erfolg nur bei `RESULT_OK`, Status `imported` und passender
`REQUEST_ID`. Ohne Bestätigung zeigt Bella einen Hinweis, keinen grünen Haken.
Ist kein Empfänger installiert, zeigt Bella einen Installations-/Updatehinweis.
Es wird keine Ersatz-Einkaufsliste angelegt und kein automatischer Versand wiederholt.

Der Android-Intent wird mit `setPackage("com.yvesproductivity.korbi")` gezielt
an Yves’ Korbi-App gerichtet. Action, Extras und Schema verwenden ebenfalls
den Namensraum `com.yvesproductivity.korbi`.

## Web: Korbi direkt öffnen

Die Weboberfläche öffnet bei einem ausdrücklichen Plus-Klick oder „Alle Zutaten
an Korbi“ diesen Link:

```javascript
const link = 'korbi://import?payload=' + encodeURIComponent(JSON.stringify(payload));
window.location.assign(link);
```

Korbi MUSS dafür das URI-Schema `korbi`, Host `import`, und den Query-Parameter
`payload` unterstützen. Der oben gezeigte zweite Android-Filter ist dafür zuständig.

```kotlin
val rawJson = when (intent.action) {
    "com.yvesproductivity.korbi.action.IMPORT_INGREDIENTS" ->
        intent.getStringExtra("com.yvesproductivity.korbi.extra.PAYLOAD")
    Intent.ACTION_VIEW -> {
        val uri = intent.data
        if (uri?.scheme == "korbi" && uri.host == "import") {
            uri.getQueryParameter("payload")
        } else null
    }
    else -> null
}
// rawJson begrenzen, JSON parsen, Schema und Felder prüfen, dann Import anzeigen.
```

`getQueryParameter` decodiert den Parameter bereits. Nicht ein zweites Mal
URL-decodieren: Pluszeichen, Prozentzeichen, Umlaute und Zeilenumbrüche müssen
erhalten bleiben. Niemals den Inhalt ausführen, als HTML rendern oder enthaltene
URLs ungeprüft öffnen. Eingehende Daten sind grundsätzlich nicht vertrauenswürdig.

Der vollständige codierte Link wird auf 8.000 Zeichen begrenzt. Das ist die
bewusste Grenze dieses Vertrags, keine zugesicherte Browsergrenze. Größere
Übergaben werden über mehrere bewusst gewählte Einzelzutaten aufgeteilt.

Am Android-Handy öffnet der Browser die installierte Korbi-App, sofern diese den
Filter hat und der Browser externe Protokolle erlaubt. Ein Desktop-Browser kann
damit nicht automatisch eine App auf einem anderen Handy öffnen. Dafür braucht
Korbi entweder einen lokalen Desktop-Protokollhandler oder später einen eigenen
Web-Import mit Anmeldung und Synchronisation. Die Weboberfläche kann nicht
zuverlässig erkennen, ob Korbi installiert ist oder den Import gespeichert hat;
sie meldet deshalb keinen bestätigten Erfolg.

### Empfohlener Ausbau: verifizierter HTTPS-App-Link und Web-Import

Korbi SOLL bei Vorliegen einer eigenen Domain zusätzlich eine HTTPS-Importseite
bereitstellen und Android App Links über `assetlinks.json` verifizieren. Dann
kann derselbe Link auf Mobilgeräten Korbi und am Rechner Korbis Web-Import öffnen.
Eine echte Ziel-URL muss Korbi noch festlegen; Bella hat dafür keine Adresse erfunden.

Für geräteübergreifenden Import kann Korbi nach ausdrücklichem Nutzerklick einen
kurzlebigen Importauftrag auf seinem Backend speichern, einen einmaligen Code
ausgeben und ihn beim angemeldeten Zielkonto atomar einlösen. Niemals Firebase-
Tokens in einen Link schreiben. Das ist ein späterer Ausbau, **kein bereits
implementierter Cloud-Transport**. Sobald Korbi Domain und Ablauf liefert, ersetzt
Bella den Custom-Scheme-Link durch diese verifizierte Schnittstelle.

## Was Korbi muss, soll und kann

**MUSS für Android und mobile Web-Übergabe:** beide Intent-Filter implementieren,
JSON lesen und validieren, Originaltexte erhalten, Ziel bestimmen, atomar
speichern, `requestId` deduplizieren und beim direkten Android-Aufruf passend
bestätigen. Keine Bella-Anmeldung oder Zugriffsrechte auf Bellas Firebase nötig.

**SOLL:** verständliche Vorschau und Korrektur, offline dauerhaft speichern,
Mengen nur bei kompatiblen Einheiten zusammenführen,
Originalrezept als Herkunft anzeigen und später verifizierte HTTPS-App-Links
sowie einen Desktop-Web-Import anbieten.

**KANN:** standardmäßige Zielliste merken, Supermarktkategorien zuordnen,
einen Rückgängig-Vorgang anbieten, Haushaltslisten synchronisieren oder passende
Produkte vorschlagen. Diese Funktionen bleiben vollständig in Korbi.

## Abnahmefälle auf Korbis Seite

1. Einzelzutat aus Bella Android empfangen, speichern, passende Bestätigung senden.
2. Browser-Link für eine und mehrere Zutaten empfangen; Sonderzeichen bleiben gleich.
3. Dieselbe Kennung erneut als Link: kein doppelter Einkaufseintrag.
4. Neue Kennung für dieselbe Zutat: bewusste erneute Übergabe korrekt behandeln.
5. `½ Bund`, `1,5 l`, `2 Bio Eier` und `nach Geschmack` bleiben verständlich.
6. Fehlende Anmeldung, Abbruch, Neustart und Speicherfehler führen nicht zu falschem Erfolg.
7. Ungültiges JSON, unbekannte Version, leere Liste, mehr als 200 Einträge und
   mehr als 65.536 Bytes werden ohne Teilimport abgelehnt.
8. Android-Rückgabe enthält exakt dieselbe Kennung wie die Anfrage.
9. Freigegebene URLs, Intent-Auflösung und Browser-Verhalten mit der echten Korbi-App testen.

## Altbestand und Zuständigkeit

Bella liest und schreibt keine Einkaufslisten mehr. Vorhandene lokale Tabellen
und Firestore-Daten werden nicht automatisch gelöscht oder an Korbi übertragen.
Favoriten werden separat mit `merge` gesichert, damit frühere Einkaufsfelder
unangetastet bleiben. Alte Clients können ihre bisherigen Einkaufsdaten noch verwenden.
Die Partner-Verknüpfung bleibt in Bella für gemeinsame Favoriten erhalten.

Eine Migration alter Einkaufslisten ist ein eigener, später zu vereinbarender
Vorgang. Die neue Schnittstelle übergibt ausschließlich bewusst ausgewählte
Rezeptzutaten. Sie gibt Korbi keine Rechte auf Bellas Konten oder Haushalte.

## Implementierungsorte in Bella Cucina

- Android-Datenformat: `project/bella-cucina/app/src/main/java/de/solvex/bellacucina/data/KorbiUebergabe.kt`
- Android-Intent: `project/bella-cucina/app/src/main/java/de/solvex/bellacucina/ui/navigation/KorbiImportContract.kt`
- Android-Start und Rückmeldung: `project/bella-cucina/app/src/main/java/de/solvex/bellacucina/ui/navigation/KorbiUebergabeAktion.kt`
- Web-Datenformat und Link: `project/bella-cucina/web/frontend/src/korbi.ts`
- Vertrag im Repository: `project/bella-cucina/docs/KORBI-UEBERGABE.md`

## Offizielle technische Referenzen

- [Android Activity Result APIs](https://developer.android.com/training/basics/intents/result)
- [Android Intents und Filter](https://developer.android.com/guide/components/intents-filters)
- [Android App Links](https://developer.android.com/training/app-links)

Die Referenzen erklären die Android-Mechanismen. Die oben genannten Action-,
Schema- und Extra-Namen sind der hier festgelegte Vertrag zwischen Bella und Korbi.
