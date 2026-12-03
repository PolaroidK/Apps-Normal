# Abhängigkeiten und Lizenzen

## npm-Pakete

WebApp (`web/frontend/`), Importdienst (`web/worker/`) und Regeltests
(`firebase/tests/`) haben eigene Lockdateien. `npm ci` stellt den geprüften
Bestand wieder her; `npm audit --audit-level=low` prüft jedes Paket. Updates
erfolgen zusammen mit Typprüfung, Tests und Build beziehungsweise Emulator.

Firebase verwendet eine zu eng begrenzte ältere gRPC-Version. WebApp und
Regeltests setzen deshalb `@grpc/grpc-js` über `overrides` auf die korrigierte
Version ab 1.14.7; die Regeltests heben außerdem glob, gaxios, uuid und Pub/Sub
auf korrigierte Versionen. Audit-Meldungen werden nicht ausgeblendet.

Die Worker-Tests prüfen Tokens mit lokal erzeugten Schlüsseln und ersetzen
ausschließlich den kostenpflichtigen Erkennungsaufruf durch eine Attrappe. Es
werden keine echten Konten oder API-Schlüssel benötigt.

## Python-Importwerkzeug

Das Importwerkzeug verwendet Firebase Admin aus `tools/rezept-import/requirements.txt`.
Für eine Paketprüfung eine virtuelle Umgebung unter `build/bella-cucina/` anlegen,
`pip-audit` und die Abhängigkeiten installieren und `python -m pip_audit`
ausführen.

## Android

AGP, Kotlin, AndroidX, Firebase und Testbibliotheken stehen im Version Catalog
`gradle/libs.versions.toml`, die Plattformwerte (minSdk, compileSdk, targetSdk,
Java-Version) gemeinsam für alle Android-Apps in
`project/gradle/android.versions.toml`. Der Gradle Wrapper verwendet eine mit
SHA-256 geprüfte Distribution.

Eine interne R8-Paketprüfung ohne Signierung ist möglich mit:

```powershell
.\project\bella-cucina\gradlew.bat -p project\bella-cucina :app:assembleRelease
```

Ohne Signierkonfiguration entsteht eine unsignierte APK unter
`build/bella-cucina/app/`; sie ist keine Nutzerauslieferung.

Quellen: [Firebase Web](https://firebase.google.com/support/release-notes/js) und
[Firebase Admin Python](https://firebase.google.com/support/release-notes/admin/python).
