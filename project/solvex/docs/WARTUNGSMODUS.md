# Wartungsmodus

Der Wartungsstatus liegt in Firestore unter `system/maintenance`. Das Dokument ist öffentlich lesbar, damit die Android-App den Hinweis vor der Anmeldung anzeigen kann. Nur Administratoren dürfen es über die Web-Seite **Wartung** verändern.

| Feld | Bedeutung |
| --- | --- |
| `enabled` | sperrt die Android-App, wenn `true` |
| `title` | Überschrift, 1–100 Zeichen |
| `message` | Erklärung, 1–600 Zeichen |
| `expectedEnd` | optionale, frei formulierte Zeitangabe, höchstens 120 Zeichen |
| `allowedAdminHashes` | SHA-256-Prüfsummen der Admin-Konto-IDs, die die Android-Sperre umgehen dürfen |
| `updatedAt` | serverseitiger Änderungszeitpunkt |

Die Android-App hört fortlaufend auf das Dokument. Bei aktiver Wartung ersetzt ein Vollbildhinweis Anmeldung und Store. Nach dem Abschalten verschwindet die Seite automatisch; eine manuelle Statusabfrage ist deshalb nicht nötig. Ausgewählte Admins dürfen die App weiter verwenden, wenn ihr Konto auf dem Gerät bereits angemeldet ist. Öffentlich stehen dafür nur Prüfsummen, keine E-Mail-Adressen oder Klartext-Konto-IDs. Ein bereits im lokalen Firestore-Cache bekannter aktiver Zustand bleibt offline sichtbar. Schlägt die erstmalige Abfrage fehl, startet die App regulär, damit ein Firebase-Ausfall nicht unbeabsichtigt einen dauerhaften Wartungsmodus erzeugt.

Die Firestore-Regeln verweigern normalen Nutzern während aktiver Wartung zusätzlich das Lesen von App-Einträgen und Bewertungen. Administratoren können den Katalog weiterhin im Web-Dashboard pflegen. Andere bereits installierte Android-Apps sind eigenständige Anwendungen und werden vom Solvex-Wartungsmodus nicht gesperrt.

Der Schalter wirkt nur mit bereitgestellten Firestore-Regeln, Web-Dashboard und einer Android-Version mit dieser Funktion. Zum Beenden wird `enabled` in der Web-Verwaltung wieder ausgeschaltet; das Dokument wird nicht gelöscht.
