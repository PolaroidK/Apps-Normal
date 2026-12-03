# Handy-Updates

## Ablauf

Ein Tipp auf eine Aktualisierung beauftragt Download und Installation für genau
dieses Paket und diesen versionCode. DownloadManager übernimmt den Download;
WorkManager führt die gespeicherte Installationswarteschlange weiter. Die
Arbeitskopie wird über den DownloadManager-Dateideskriptor in den privaten Cache
gelesen. Paketname und Versionsnummer werden vor der Übergabe an PackageInstaller
geprüft. Android übernimmt weiterhin Signaturprüfung und Sicherheitsentscheidungen.

Es gibt höchstens eine aktive Installationssession. Weitere fertige Downloads
warten. Ein Solvex-Selbstupdate wartet auf andere beauftragte Apps. Abbrüche starten
nicht automatisch erneut. Ein bewusst angeforderter Wiederholungsversuch verwendet
eine erfolgreich heruntergeladene APK erneut; eine APK mit falschem Paket oder
falscher Version wird verworfen und muss erneut geladen werden.

Seit Android 12 beantragt Solvex für bestehende Installationen Updates ohne
zusätzliche Installationsbestätigung. Android entscheidet anhand seiner Regeln,
unter anderem Installationsquelle und Ziel-API. Erstinstallationen verlangen
weiterhin eine Bestätigung. Ein vorhandener Katalogeintrag ist kein Nachweis,
dass Solvex als Installationsquelle registriert ist.

Systembestätigungen werden in der geöffneten App angezeigt. Im Hintergrund öffnet
eine Benachrichtigung direkt den Systemdialog, ohne Umweg über einen Receiver.
Die Bestätigungsanfrage und Session-ID bleiben gespeichert; beim erneuten Öffnen
werden aktive Sessions abgeglichen und erforderliche Benachrichtigungen
wiederhergestellt. Ein explizites Android-„Stopp erzwingen“ wird erst nach erneutem
Öffnen der App aufgeholt. Fehlende Installationsberechtigung bleibt als bedienbarer
Zustand erhalten. Nach Freigabe in den Systemeinstellungen wird fortgesetzt.

Der Abschluss wird anhand der tatsächlich installierten Versionsnummer erkannt,
nicht bloß daran, dass das Paket schon vorhanden ist. „Alle aktualisieren“
beauftragt Handy- und gegebenenfalls Watch-Updates unabhängig voneinander.

## Android-Referenzen

- https://developer.android.com/reference/android/content/pm/PackageInstaller.SessionParams#setRequireUserAction(int)
- https://developer.android.com/about/versions/12/behavior-changes-12#notification-trampolines
- https://developers.google.com/android/play-protect/warning-dev-guidance
