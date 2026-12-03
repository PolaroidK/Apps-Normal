package de.solvex.plansync.privacy

/**
 * Die Datenschutzerklärung, wie sie in der App erscheint.
 *
 * Der Text liegt im Anwendungspaket und nicht hinter einer Adresse im Netz: Wer
 * wissen will, was mit seinen Daten geschieht, soll das auch ohne Verbindung
 * nachlesen können.
 *
 * Rechtsgrundlage ist Art. 6 Abs. 1 lit. b DSGVO – die Verarbeitung ist zur
 * Erfüllung des Vertrags erforderlich. Wer PlanSync nutzt, für den *ist* das
 * Speichern und Teilen der Schichten die Leistung. Deshalb wird hier zur
 * Kenntnis genommen und nicht eingewilligt.
 */
internal data class PrivacySection(
    val title: String,
    val body: String,
)

internal const val PRIVACY_STAND = "Stand: 23. August 2026"

internal const val PRIVACY_SUMMARY =
    "PlanSync speichert dein Profil und deine Schichten auf Servern von Google, " +
        "damit sie auf allen deinen Geräten stehen und mit deiner Gruppe geteilt " +
        "werden können.\n\n" +
        "Nichts davon wird ausgewertet, verkauft oder weitergegeben. Konto und " +
        "Daten kannst du jederzeit löschen."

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
        title = "Welche Daten",
        body = "Zur Anmeldung: deine E-Mail-Adresse und ein verschlüsselt " +
            "hinterlegtes Passwort.\n\n" +
            "Dein Profil: Name, Unternehmen, Bundesland, Wochenstunden und " +
            "Arbeitstage pro Woche.\n\n" +
            "Deine Schichten: Zeiten, Art und Anmerkungen.\n\n" +
            "Für Benachrichtigungen eine Gerätekennung von Firebase Cloud " +
            "Messaging. Sie sagt nichts über dich aus, richtet die Meldung aber " +
            "an dein Gerät.\n\n" +
            "Technisch notwendige Angaben des Anbieters: eine Nutzerkennung, " +
            "Zeitpunkte von Erstellung und letzter Anmeldung sowie – " +
            "vorübergehend, zur Abwehr von Missbrauch – die IP-Adresse.",
    ),
    PrivacySection(
        title = "Was deine Gruppe sieht",
        body = "Das ist der Punkt, der am ehesten übersehen wird: PlanSync ist zum " +
            "Abgleichen gedacht. Bist du einer Gruppe zugeordnet, sehen die " +
            "anderen Mitglieder deine Schichten und deinen Namen – das ist der " +
            "Zweck der Sache und keine Nebenwirkung.\n\n" +
            "Deine E-Mail-Adresse, dein Passwort und deine Arbeitszeitangaben " +
            "gehören nicht dazu.\n\n" +
            "Wer nicht in deiner Gruppe ist, sieht nichts davon.",
    ),
    PrivacySection(
        title = "Wozu und auf welcher Grundlage",
        body = "Die Daten werden gespeichert, damit dein Plan auf allen Geräten " +
            "gleich ist und die Gruppe ihn abgleichen kann. Genau das ist der " +
            "Zweck der App.\n\n" +
            "Rechtsgrundlage ist Art. 6 Abs. 1 lit. b DSGVO: Die Verarbeitung ist " +
            "zur Erfüllung des Vertrags erforderlich. Eine gesonderte Einwilligung " +
            "braucht es dafür nicht – wohl aber diese Information.\n\n" +
            "Es findet keine Auswertung statt, keine Werbung, kein Profiling und " +
            "keine automatisierte Entscheidungsfindung.",
    ),
    PrivacySection(
        title = "Wer sie verarbeitet",
        body = "Anmeldung, Speicherung und Benachrichtigungen laufen über Firebase " +
            "Authentication, Cloud Firestore und Cloud Messaging, angeboten von " +
            "Google Ireland Limited, Gordon House, Barrow Street, Dublin 4, " +
            "Irland. Grundlage ist ein Auftragsverarbeitungsvertrag nach Art. 28 " +
            "DSGVO.\n\n" +
            "Ein Zugriff aus Drittländern durch den Anbieter im Rahmen von Wartung " +
            "und Missbrauchsabwehr ist nicht ausgeschlossen; er stützt sich auf " +
            "die Standardvertragsklauseln der Europäischen Kommission.",
    ),
    PrivacySection(
        title = "Wie lange",
        body = "Konto und Daten bleiben gespeichert, bis du sie löschst. Es gibt " +
            "keine automatische Löschung nach Ablauf einer Frist, damit auch " +
            "zurückliegende Schichten nachvollziehbar bleiben.",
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
            "beschränken den Zugriff auf dein Konto und deine Gruppe.\n\n" +
            "Wenn du dieses Gerät mit anderen teilst, bedenke: Ein angemeldetes " +
            "Konto bleibt angemeldet, bis du dich abmeldest.",
    ),
)
