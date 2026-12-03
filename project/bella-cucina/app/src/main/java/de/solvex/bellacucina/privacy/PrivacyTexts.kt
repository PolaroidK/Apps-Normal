package de.solvex.bellacucina.privacy

/**
 * Die Datenschutzerklärung, wie sie in der App erscheint.
 *
 * Der Text liegt im Anwendungspaket und nicht hinter einer Adresse im Netz: Wer
 * wissen will, was mit seinen Daten geschieht, soll das auch ohne Verbindung
 * nachlesen können.
 *
 * Rechtsgrundlage ist Art. 6 Abs. 1 lit. b DSGVO – die Verarbeitung ist zur
 * Erfüllung des Vertrags erforderlich. Deshalb wird hier zur Kenntnis genommen
 * und nicht eingewilligt; die Begründung steht in
 * [PrivacyAcknowledgementRepository].
 */
internal data class PrivacySection(
    val title: String,
    val body: String,
)

internal const val PRIVACY_STAND = "Stand: 6. September 2026"

internal const val PRIVACY_SUMMARY =
    "Rezepte werden aus der Cloud geladen. Mit Konto werden deine Favoriten " +
        "und dein Anzeigename auf Servern von Google gespeichert.\n\n" +
        "Mit dem Zutaten-Plus übergibst du die ausgewählte Zutat und Rezeptangaben " +
        "an Korbi. Bella Cucina führt keine eigene Einkaufsliste mehr."

internal val PRIVACY_SECTIONS: List<PrivacySection> = listOf(
    PrivacySection(
        title = "Wer dafür verantwortlich ist",
        body = "Benjamin Alexander Klewer\n" +
            "Roedernallee 121\n" +
            "13437 Berlin\n" +
            "Solvex@mail.de\n\n" +
            "Fragen zum Datenschutz, Auskunft über gespeicherte Daten und die " +
            "Löschung eines Kontos gehen an diese Adresse.",
    ),
    PrivacySection(
        title = "Ohne Konto",
        body = "Rezepte werden aus der Cloud geladen und lokal zwischengespeichert. " +
            "Favoriten bleiben ohne Konto lokal. Beim Zutaten-Plus werden " +
            "die ausgewählte Zutat und Rezeptangaben an Korbi übergeben.",
    ),
    PrivacySection(
        title = "Mit Konto: welche Daten",
        body = "Zur Anmeldung: deine E-Mail-Adresse und ein verschlüsselt " +
            "hinterlegtes Passwort.\n\n" +
            "Dein Anzeigename – standardmäßig der Teil deiner E-Mail-Adresse vor " +
            "dem @, änderbar in der App.\n\n" +
            "Deine gemerkten Rezepte.\n\n" +
            "Technisch notwendige Angaben des Anbieters: eine Nutzerkennung, " +
            "Zeitpunkte von Erstellung und letzter Anmeldung sowie – " +
            "vorübergehend, zur Abwehr von Missbrauch – die IP-Adresse.",
    ),
    PrivacySection(
        title = "Zutaten an Korbi",
        body = "Erst wenn du auf das Plus tippst, werden die ausgewählte Zutatenzeile, " +
            "Rezeptname, Rezeptkennung und die Ausbeute an Korbi übergeben. " +
            "Bella übermittelt dafür keine Kontodaten, E-Mail-Adressen oder Tokens. " +
            "Korbi verwaltet die übergebenen Zutaten eigenständig. " +
            "Alte Einkaufsdaten werden von Bella nicht mehr verwendet und nicht automatisch gelöscht.",
    ),
    PrivacySection(
        title = "Gemeinsame Favoriten",
        body = "Über die Partner-Verknüpfung teilen Haushaltsmitglieder eine Favoritenauswahl. " +
            "Alle Mitglieder können diese Auswahl lesen und ändern. Herkunftsangaben " +
            "können die E-Mail-Adresse des hinzufügenden Kontos enthalten. " +
            "Beim Trennen wird deine persönliche Auswahl wieder angezeigt; die gemeinsame bleibt bestehen.",
    ),
    PrivacySection(
        title = "Wozu und auf welcher Grundlage",
        body = "Die Daten werden gespeichert, damit deine Auswahl einen " +
            "Gerätewechsel übersteht.\n\n" +
            "Rechtsgrundlage ist Art. 6 Abs. 1 lit. b DSGVO: Die Verarbeitung ist " +
            "zur Erfüllung des Vertrags erforderlich. Eine gesonderte Einwilligung " +
            "braucht es dafür nicht – wohl aber diese Information.\n\n" +
            "Es findet keine Auswertung statt, keine Werbung, kein Profiling und " +
            "keine automatisierte Entscheidungsfindung.",
    ),
    PrivacySection(
        title = "Wer sie verarbeitet",
        body = "Anmeldung und Speicherung laufen über Firebase Authentication und " +
            "Cloud Firestore, angeboten von Google Ireland Limited, Gordon House, " +
            "Barrow Street, Dublin 4, Irland. Grundlage ist ein " +
            "Auftragsverarbeitungsvertrag nach Art. 28 DSGVO.\n\n" +
            "Ein Zugriff aus Drittländern durch den Anbieter im Rahmen von Wartung " +
            "und Missbrauchsabwehr ist nicht ausgeschlossen; er stützt sich auf " +
            "die Standardvertragsklauseln der Europäischen Kommission.",
    ),
    PrivacySection(
        title = "Wie lange",
        body = "Konto und Daten bleiben gespeichert, bis du sie löschst. Es gibt " +
            "keine automatische Löschung nach Ablauf einer Frist.",
    ),
    PrivacySection(
        title = "Deine Rechte",
        body = "Dir stehen zu: Auskunft (Art. 15), Berichtigung (Art. 16), Löschung " +
            "(Art. 17), Einschränkung der Verarbeitung (Art. 18), " +
            "Datenübertragbarkeit (Art. 20) und Widerspruch (Art. 21).\n\n" +
            "Außerdem hast du das Recht, dich bei einer Aufsichtsbehörde zu " +
            "beschweren, etwa der Berliner Beauftragten für Datenschutz und " +
            "Informationsfreiheit.",
    ),
    PrivacySection(
        title = "Sicherheit",
        body = "Die Übertragung erfolgt verschlüsselt. Serverseitige Regeln " +
            "beschränken den Zugriff auf persönliche Kontodaten. Rezepte und Kategorien sind öffentlich lesbar.\n\n" +
            "Wenn du dieses Gerät mit anderen teilst, bedenke: Ein angemeldetes " +
            "Konto bleibt angemeldet, bis du dich abmeldest.",
    ),
)
