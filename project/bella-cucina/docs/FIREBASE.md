# Firebase-Sicherheitsregeln

Die Regeln entscheiden, wer Rezepte, persönliche Daten, gemeinsame Favoriten und Bilder lesen oder ändern darf. Historische Einkaufsdaten bleiben geschützt; die aktuelle App führt keine eigene Einkaufsliste mehr.
Sie sind die einzige Absicherung: App und WebApp sprechen direkt mit Firestore und
Storage, es gibt keinen Server dazwischen, der etwas nachprüfen könnte.

| Datei | Gilt für |
| --- | --- |
| [`firestore.rules`](../firebase/firestore.rules) | Rezepte, Konten, Haushalte, Sync-Codes |
| [`firestore.indexes.json`](../firebase/firestore.indexes.json) | Zusammengesetzte Indizes der Rezeptvorschläge |
| [`storage.rules`](../firebase/storage.rules) | Rezeptbilder |
| [`storage-cors.json`](../firebase/storage-cors.json) | Lesezugriff des Browsers auf Bilder für den Offline-Download |
| [`tests/`](../firebase/tests) | Prüfung beider Regelwerke gegen den Emulator |

## Prüfen

```powershell
npm --prefix project/bella-cucina/firebase/tests ci
npm --prefix project/bella-cucina/firebase/tests run test:changed
```

Der Firestore-Emulator läuft auf der JVM und verlangt **JDK 21 oder neuer**. Ist im
`PATH` ein älteres Java, muss `JAVA_HOME` vorher gesetzt werden – Android Studio
bringt ein passendes JDK mit. In der CI läuft dieselbe Prüfung in
`bella-cucina-check.yml` (Job `firebase`).

Die Tests laufen ohne Zugriff auf das echte Projekt. Sie prüfen ausdrücklich auch,
was **verboten** bleiben muss; das ist der Teil, der beim Ändern von Regeln
gefährlich ist. Fehler in Regeln sind still – ein abgelehnter Zugriff sieht in der
App aus wie eine leere Liste. Deshalb decken die Tests auch drei früher
aufgetretene Fehler ab: abgelaufene Testregeln in Storage, `contains(...)` auf
einer Zeichenkette in den Firestore-Regeln und `request.resource` beim Löschen
in den Storage-Regeln.

## Veröffentlichen

Aus der Repository-Wurzel, nach bestandenen Tests:

```powershell
firebase deploy --config project/bella-cucina/firebase.json --only firestore,storage --project rezeptapp-37253
```

Eine veröffentlichte Regel wirkt sofort für alle Geräte. Die CORS-Einstellung des
Bilder-Buckets wird getrennt angewandt; sie erlaubt nur GET und HEAD von Bella
Hosting und den lokalen Entwicklungsadressen und ändert keine Lese- oder
Schreibrechte:

```powershell
gcloud storage buckets update gs://rezeptapp-37253.firebasestorage.app --cors-file=project/bella-cucina/firebase/storage-cors.json
```

## Wer darf was

- **Rezepte und eigene Kategorien lesen**: auch ohne Anmeldung.
- **Rezepte schreiben und löschen**: nur die in den Regeln aufgezählte uid. Der
  Import kostet Geld und verändert den Bestand für alle Geräte, deshalb eine
  Aufzählung und kein „angemeldet genügt".
- **Eigene Daten** (Anzeigename, Haushaltszuordnung, gesicherte Favoriten,
  historische persönliche Einkaufsdaten): nur das eigene Konto.
- **Gemeinsame Favoriten und historische Einkaufsdaten**: wer den Haushalt angelegt hat, und wessen
  Kontodokument auf ihn zeigt.
- **Sync-Codes**: gezielt abrufbar (das ist der Beitritt), aber nicht auflistbar.
  Ein Code lässt sich nur für den **eigenen** Haushalt ausstellen – sonst könnte
  sich jemand selbst eine Einladung in einen fremden Haushalt schreiben.
- **Bilder**: lesen über das SDK jedes angemeldete Konto; hochladen, ersetzen und
  löschen nur die eingetragene uid, und nur Bilder unter 5 MB.

Die Anzeige gespeicherter Bilder läuft an diesen Regeln vorbei: `getDownloadURL()`
liefert eine Adresse mit eigenem Token, die der Browser ohne Anmeldung lädt. Das ist
so gewollt und der Grund, warum `allow read` hier nur SDK-Zugriffe betrifft.
