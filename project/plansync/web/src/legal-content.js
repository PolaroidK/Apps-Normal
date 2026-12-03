export const LEGAL_CONTENT = {
  '/impressum': {
    eyebrow: 'Rechtliches',
    title: 'Impressum',
    sections: [
      ['Angaben gemäß § 5 DDG', 'Benjamin Alexander Klewer\nRoedernallee 121\n13437 Berlin\nDeutschland'],
      ['Kontakt', 'E-Mail: solvex@mail.de'],
      ['Verantwortlich für PlanSync', 'Benjamin Alexander Klewer\nRoedernallee 121\n13437 Berlin'],
      ['Verbraucherstreitbeilegung', 'Ich bin nicht verpflichtet und nicht bereit, an Streitbeilegungsverfahren vor einer Verbraucherschlichtungsstelle teilzunehmen.'],
    ],
  },
  '/datenschutz': {
    eyebrow: 'Rechtliches',
    title: 'Datenschutz',
    sections: [
      ['Stand', '24. Mai 2026'],
      ['Verantwortlicher', 'Verantwortlich für die Verarbeitung personenbezogener Daten in PlanSync ist:\nBenjamin Alexander Klewer\nRoedernallee 121\n13437 Berlin\nE-Mail: solvex@mail.de\nEine telefonische Kontaktmöglichkeit besteht nicht.'],
      ['Kurzfassung', 'PlanSync verarbeitet nur Daten, die für Anmeldung, Profil, Dienstplanung, Synchronisation, Benachrichtigungen und Wear-OS-Kopplung benötigt werden. Die App ist nicht für die Veröffentlichung von Dienstplänen gegenüber unbeteiligten Dritten gedacht.'],
      ['Verarbeitete Daten', 'Kontodaten: E-Mail-Adresse, Nutzer-ID und Anmeldedaten über Firebase Authentication.\nProfildaten: Anzeigename, Unternehmen, Bundesland, Wochenstunden, Arbeitstage, Urlaubsangaben, Farbschema und Anzeigeeinstellungen.\nDienstplandaten: Datum, Uhrzeit, Schichttyp, eigene Texte, Notizen, Status wie Frei, Urlaub, Schule oder Krank.\nSynchronisationsdaten: Sync-Code, Gruppenmitgliedschaft, Partneranfragen, verbundene Nutzer und Wear-Kopplungscodes.\nTechnische Daten: Firebase-Geräte-/Push-Token, Zeitstempel, Protokolldaten der eingesetzten Firebase-Dienste und technische Verbindungsdaten.'],
      ['Zwecke der Verarbeitung', 'Die Daten werden verarbeitet, um Nutzerkonten bereitzustellen, Dienstpläne zu speichern und anzuzeigen, Monatsstunden und Urlaub zu berechnen, Dienstpläne mit verbundenen Partnern zu synchronisieren, Benachrichtigungen zu versenden, Wear OS und Widgets zu versorgen sowie die App technisch sicher und funktionsfähig zu betreiben.'],
      ['Rechtsgrundlagen', 'Soweit die Verarbeitung für die Nutzung von PlanSync erforderlich ist, erfolgt sie regelmäßig zur Vertragserfüllung oder zur Durchführung vorvertraglicher Maßnahmen. Technisch notwendige Verarbeitung kann außerdem auf berechtigtem Interesse an einem sicheren und zuverlässigen Betrieb beruhen. Falls freiwillige Angaben oder besondere Kategorien personenbezogener Daten verarbeitet werden, kann eine Einwilligung erforderlich sein.'],
      ['Besondere Kategorien personenbezogener Daten', 'Der Schichttyp "Krank" und vergleichbare Notizen können Rückschlüsse auf Gesundheit zulassen. Bitte trage in freien Textfeldern keine sensiblen Details ein, die für die Dienstplanung nicht notwendig sind. Falls solche Daten genutzt werden, sollte dies nur freiwillig und mit besonderer Vorsicht erfolgen.'],
      ['Synchronisation mit Partnern', 'Wenn du dein Konto per Sync-Code mit einer anderen Person verbindest, können verbundene Nutzer die für die gemeinsame Dienstplanung freigegebenen Dienstplandaten sehen. Die Verbindung kann in der App getrennt werden. Danach werden keine neuen gemeinsamen Ansichten mehr bereitgestellt; bereits technisch gespeicherte Daten können bis zur Löschung weiter vorhanden sein.'],
      ['Push-Benachrichtigungen und Wear OS', 'Für Benachrichtigungen können Firebase Cloud Messaging Tokens gespeichert werden. Für Wear OS werden kurz gültige Kopplungscodes und ein technischer Anmeldetoken verwendet, damit die Uhr mit dem richtigen Konto verbunden werden kann.'],
      ['Eingesetzte Dienstleister', 'PlanSync nutzt Dienste von Google Firebase, insbesondere Firebase Authentication, Cloud Firestore, Firebase Hosting, Cloud Functions und Firebase Cloud Messaging. Diese Dienste verarbeiten Daten als technische Infrastruktur für Anmeldung, Speicherung, Hosting, Funktionen und Benachrichtigungen.'],
      ['Drittlandübermittlung', 'Bei der Nutzung von Google Firebase kann eine Verarbeitung durch Google-Unternehmen oder Unterauftragnehmer außerhalb der Europäischen Union nicht ausgeschlossen werden. Dafür kommen die von Google bereitgestellten Datenschutzmechanismen und vertraglichen Garantien in Betracht.'],
      ['Speicherdauer', 'Konten, Profile und Dienstplandaten werden gespeichert, solange das Konto besteht oder die Daten für die Nutzung von PlanSync benötigt werden. Sync- und Wear-Codes sind technisch auf kurze Nutzung ausgelegt oder können erneuert werden. FCM-Tokens können gelöscht werden, wenn sie ungültig sind oder Benachrichtigungen nicht mehr genutzt werden. Löschanfragen können über die Kontaktadresse gestellt werden.'],
      ['Deine Rechte', 'Du hast nach Maßgabe der DSGVO insbesondere Rechte auf Auskunft, Berichtigung, Löschung, Einschränkung der Verarbeitung, Datenübertragbarkeit und Widerspruch. Wenn eine Verarbeitung auf Einwilligung beruht, kannst du diese Einwilligung mit Wirkung für die Zukunft widerrufen.'],
      ['Beschwerderecht', 'Du hast das Recht, dich bei einer Datenschutzaufsichtsbehörde zu beschweren. Zuständig kann insbesondere die Aufsichtsbehörde deines Wohnorts oder des Sitzes des Verantwortlichen sein.'],
      ['Pflicht zur Bereitstellung', 'Für die Nutzung eines Kontos sind bestimmte Daten wie E-Mail-Adresse und Dienstplandaten erforderlich. Ohne diese Angaben können zentrale Funktionen wie Anmeldung, Speicherung und Synchronisation nicht bereitgestellt werden.'],
      ['Automatisierte Entscheidungen', 'PlanSync trifft keine Entscheidungen mit rechtlicher Wirkung ausschließlich automatisiert und erstellt kein Profiling zu Werbe- oder Scoringzwecken.'],
      ['Cookies und Analyse', 'PlanSync setzt im aktuellen Web-Frontend keine eigenen Analyse- oder Marketing-Cookies ein. Firebase kann technisch notwendige Speicherungen oder Verbindungsdaten verwenden, damit Anmeldung und App-Betrieb funktionieren. Schriftarten werden mit der Web-App selbst ausgeliefert und nicht von Servern Dritter geladen.'],
      ['Sicherheit', 'Der Zugriff auf Dienstplandaten ist über Firebase Authentication und Firestore-Sicherheitsregeln beschränkt. Trotzdem sollten keine unnötigen sensiblen Details in freien Textfeldern eingetragen werden.'],
    ],
  },
}

