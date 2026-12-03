package de.solvex.wear

/**
 * Verbindlicher Kommunikationsvertrag zwischen der Handy-App (`:app`) und der
 * Wear-OS-App (`:wear`).
 *
 * Beide Apps werden getrennt installiert und aktualisiert. Ein Pfad oder eine
 * Capability darf deshalb nicht einseitig umbenannt werden: Auf der Gegenseite
 * kann eine ältere Version laufen. Eine Umbenennung erfordert einen
 * Übergangszeitraum, in dem beide Namen akzeptiert werden.
 */
object WearContract {

    /** Nachrichtenpfade für `MessageClient`. */
    object Path {

        /** Handy → Uhr: Verbindungstest. Antwort ist [PONG]. */
        const val PING = "/ping"

        /** Uhr → Handy: Antwort auf [PING]. */
        const val PONG = "/pong"

        /**
         * Handy → Uhr: zyklischer Heartbeat. Antwort ist [SYNC_PONG].
         *
         * Beantwortet wird er **allein von der offenen Uhr-App**, nicht vom
         * WearableListenerService. Die Antwort treibt die Ampel der Handy-App,
         * und deren Grün soll bedeuten, dass Solvex auf der Uhr offen ist.
         */
        const val SYNC_PING = "/sync_ping"

        /** Uhr → Handy: Antwort auf [SYNC_PING]; belegt eine offene Uhr-App. */
        const val SYNC_PONG = "/sync_pong"

        /**
         * Uhr → Handy: Verbindungstest der Uhr. Antwort ist [WATCH_CONNECTION_PONG].
         *
         * Spiegelbild zu [SYNC_PING]: Auch hier antwortet allein die offene
         * Handy-App, damit die Ampel der Uhr dasselbe bedeutet.
         */
        const val WATCH_CONNECTION_PING = "/watch_connection_ping"

        /** Handy → Uhr: Antwort auf [WATCH_CONNECTION_PING]. */
        const val WATCH_CONNECTION_PONG = "/watch_connection_pong"

        /** Handy → Uhr: fordert die Liste der auf der Uhr installierten Apps an. */
        const val WATCH_APPS_REQUEST = "/watch_apps_request"

        /** Uhr → Handy: JSON-Array der installierten Watch-Apps. */
        const val WATCH_APPS_RESPONSE = "/watch_apps_response"

        /** Uhr → Handy: Bestätigung der vollständig empfangenen APK (Nutzlast: Bytezahl). */
        const val TRANSFER_RECEIVED = "/transfer_received"
    }

    /** Kanalpfade für `ChannelClient`. */
    const val CHANNEL_APK_TRANSFER = "/apk_transfer"

    /**
     * Wear-Capabilities.
     *
     * Die Werte sind zusätzlich als Ressource hinterlegt, weil Play Services sie
     * aus dem Manifest-Ressourcenbestand liest und dort keine Kotlin-Konstante
     * referenziert werden kann:
     * - [PHONE_APP] in `app/src/main/res/values/wearable_capabilities.xml`
     * - [WATCH_AGENT] in `wear/src/main/res/values/wearable.xml`
     *
     * Wird einer der Werte geändert, MUSS die zugehörige Ressource mitgeändert
     * werden. `WearContractTest` hält die Namen hier fest.
     *
     * Auf beide Ressourcen verweist nichts – weder Code noch Manifest. Der
     * Ressourcen-Shrinker hält sie deshalb für unbenutzt und warf sie aus dem
     * Release-APK, worauf sich Handy und Uhr nicht mehr fanden. Jedes der
     * beiden Module hält sie über `src/main/res/raw/keep.xml` fest; die
     * jeweilige `build.gradle.kts` prüft beim Konfigurieren, dass diese Regel
     * noch da ist.
     */
    object Capability {

        /** Von der Handy-App bereitgestellt; die Uhr sucht das Handy darüber. */
        const val PHONE_APP = "solvex_phone_app"

        /** Von der Wear-App bereitgestellt; das Handy sucht die Uhr darüber. */
        const val WATCH_AGENT = "solvex_watch_agent"
    }
}
