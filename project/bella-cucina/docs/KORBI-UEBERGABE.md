# Schnittstelle Bella Cucina → Korbi

Vertragsversion 1

Bella Cucina führt keine eigene Einkaufsliste. Das Plus neben einer Zutat
übergibt diese Zutat an die App Korbi, im Web zusätzlich „Alle Zutaten an Korbi“.
Korbi führt die Einkaufsliste, verarbeitet Mengen und Einheiten, verwaltet
Haushalte und synchronisiert seine eigenen Daten. Diese Seite legt fest, was Bella
sendet und welche Antwort Bella als Erfolg wertet.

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
damit keine App auf einem Handy öffnen. Die Weboberfläche kann nicht erkennen, ob
Korbi installiert ist oder den Import gespeichert hat; sie meldet deshalb keinen
bestätigten Erfolg.

## Anforderungen an den Empfänger

Damit Übergaben aus Android und mobilem Web ankommen, muss der Empfänger beide
Intent-Filter umsetzen, das JSON lesen und prüfen, Originaltexte erhalten, das Ziel
bestimmen, atomar speichern, `requestId` deduplizieren und beim direkten
Android-Aufruf wie oben bestätigen. Eine Bella-Anmeldung oder Zugriff auf Bellas
Firebase ist nicht nötig. Ungültiges JSON, eine unbekannte Version, eine leere Liste,
mehr als 200 Einträge oder mehr als 65.536 Bytes werden ohne Teilimport abgelehnt.

## Abgrenzung

Bella liest und schreibt keine Einkaufslisten. Vorhandene lokale Tabellen und
Firestore-Daten aus älteren Versionen werden weder gelöscht noch an Korbi
übertragen. Favoriten werden mit `merge` gesichert, damit frühere Einkaufsfelder
unangetastet bleiben; die Partner-Verknüpfung bleibt für gemeinsame Favoriten
erhalten. Die Schnittstelle übergibt ausschließlich bewusst ausgewählte
Rezeptzutaten und gibt Korbi keine Rechte auf Bellas Konten oder Haushalte.

## Implementierungsorte in Bella Cucina

- Android-Datenformat: `project/bella-cucina/app/src/main/java/de/solvex/bellacucina/data/KorbiUebergabe.kt`
- Android-Intent: `project/bella-cucina/app/src/main/java/de/solvex/bellacucina/ui/navigation/KorbiImportContract.kt`
- Android-Start und Rückmeldung: `project/bella-cucina/app/src/main/java/de/solvex/bellacucina/ui/navigation/KorbiUebergabeAktion.kt`
- Web-Datenformat und Link: `project/bella-cucina/web/frontend/src/korbi.ts`

## Offizielle technische Referenzen

- [Android Activity Result APIs](https://developer.android.com/training/basics/intents/result)
- [Android Intents und Filter](https://developer.android.com/guide/components/intents-filters)
- [Android App Links](https://developer.android.com/training/app-links)

Die Referenzen erklären die Android-Mechanismen. Die oben genannten Action-,
Schema- und Extra-Namen sind der hier festgelegte Vertrag zwischen Bella und Korbi.
