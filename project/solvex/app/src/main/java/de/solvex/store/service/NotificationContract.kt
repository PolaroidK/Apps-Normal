package de.solvex.store.service

/**
 * Schlüssel der Push-Nutzlast aus `firebase/functions/index.js`
 * (`sendTopicNotification`).
 *
 * Firebase Cloud Messaging stellt eine Nachricht auf zwei Wegen zu:
 *
 * - **App im Vordergrund:** [SolvexMessagingService.onMessageReceived] läuft und
 *   baut die Benachrichtigung samt Intent selbst.
 * - **App im Hintergrund oder beendet:** Die Systemleiste übernimmt, startet die
 *   Launcher-Activity und legt die `data`-Nutzlast unverändert als
 *   Intent-Extras ab.
 *
 * Beide Wege müssen deshalb dieselben Schlüsselnamen verwenden, sonst liest die
 * Oberfläche je nach Zustellweg ins Leere. Die Namen hier sind die der
 * `data`-Nutzlast; [SolvexMessagingService] richtet sich danach.
 */
object NotificationContract {

    /** Zielbereich der App: [TARGET_UPDATES] oder [TARGET_STORE]. */
    const val NAVIGATE_TO = "navigate_to"

    /** Firestore-Dokument-ID der betroffenen App; Ziel der Detailnavigation. */
    const val APP_ID = "appId"

    /** Android-Paketname der betroffenen App. */
    const val PACKAGE_NAME = "packageName"

    /** Anlass der Nachricht: `new_app` oder `app_update`. */
    const val TYPE = "type"

    /** Wert von [NAVIGATE_TO] für eine aktualisierbare App. */
    const val TARGET_UPDATES = "updates"

    /** Wert von [NAVIGATE_TO] für eine neu veröffentlichte App. */
    const val TARGET_STORE = "store"
}
