# Datenschutzhinweise der Android-App

Die Hinweise stehen als offline lesbarer Text in
`app/src/main/java/de/solvex/store/privacy/PrivacyTexts.kt`. Sie beschreiben das
tatsächliche Verhalten der Android-App; die Web-Erklärung des Dashboards ist ein
eigener Text.

## Inhalt der Hinweise

- **Dienste:** Firebase Authentication, Firestore, Storage, Functions und
  Messaging werden namentlich genannt. Es gibt keine pauschale Zusicherung, dass
  außer Kontodaten nichts verarbeitet wird.
- **Bewertungen:** Berechtigte App-Nutzer und Admins lesen vollständige
  Bewertungsdatensätze einschließlich E-Mail-Adresse (`firebase/firestore.rules`).
  Das Bewertungsformular weist darauf hin.
- **Nutzerprofil:** Neben dem Nutzer selbst lesen Admins das Profil.
- **Kontolöschung:** `deleteUserAccount` entfernt Auth-Konto und Nutzerprofil,
  nicht aber die Bewertungen unter `apps/{appId}/ratings`.
- **Anmeldung:** Firebase Authentication übernimmt die Anmeldung; Admins können
  ein Anfangspasswort vergeben.
- **Lokale Verarbeitung:** Update-Warteschlange, Einstellungen,
  Installationsabfrage, Watch-Daten und Android-Sicherung.

## Kenntnisnahme

Die Kenntnisnahme ist an die Nutzerkennung gebunden und wird lokal sowie im
Konto gespeichert (`PrivacyAcknowledgementRepository`). Der Kontoabgleich wartet
höchstens vier Sekunden; danach gilt der lokale Stand, ein fehlgeschlagener
Abgleich wird beim nächsten Start wiederholt. Ändert sich der Inhalt sachlich,
wird `PRIVACY_VERSION` erhöht und der Hinweis einmal erneut vorgelegt; das
Datum steht in `PRIVACY_STAND`. Ein Einwilligungsfeld für Werbung oder Tracking
gibt es nicht.

## Cloud-Standorte und Aufbewahrung

Diese Werte stammen aus der Firebase- und Google-Cloud-Konsole und stehen auch im
Android-Text. Ändert sich eine Einstellung, werden beide Stellen gemeinsam
angepasst.

| Einstellung | Wert |
| --- | --- |
| Firestore `(default)` | Standort `eur3` |
| Firestore-Notfallwiederherstellung | PITR aus, keine Sicherungsaufbewahrung |
| Cloud Functions | `europe-west1` |
| Storage `solvex-ba8d1.firebasestorage.app` | `us-east1` (South Carolina, USA) |
| Storage-Löschung | vorläufiges Löschen 7 Tage, keine Objektversionierung, keine Aufbewahrungs- oder Lebenszyklusregeln |
| Google Analytics | Projektverknüpfung vorhanden; die Android-App enthält kein Analytics-SDK |

Fundorte: Firebase → Projekteinstellungen → Datenschutz; Firestore → Daten /
Notfallwiederherstellung; Functions → Dashboard; Google Cloud → Storage → Bucket
→ Konfiguration.

## Offene Punkte

- Eine individuell abgeschlossene Auftragsverarbeitungsvereinbarung ist in der
  Konsole nicht ausgewiesen; öffentliche Google-Bedingungen ersetzen keinen
  Nachweis der konkreten Vertragslage.
- Betriebliche Löschfristen und die rechtliche Einordnung des Zugangsverhältnisses
  sind außerhalb des Codes zu dokumentieren.
- Die Web-Erklärung weicht von den Android-Hinweisen ab und braucht vor einer
  gemeinsamen Veröffentlichung einen Abgleich.

## Grundlagen

- [Firebase: Privacy and Security](https://firebase.google.com/support/privacy)
- [Firebase-Installationen](https://firebase.google.com/docs/projects/manage-installations)
- [DSGVO, insbesondere Artikel 6, 12–14 und 15–21](https://eur-lex.europa.eu/legal-content/DEU/TXT/PDF/?uri=celex%3A32016R0679)
