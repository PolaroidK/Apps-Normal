package de.solvex.store.service

import java.util.Base64

/** FCM-Themen für neue Apps und paketgenaue Updates. */
object NotificationTopics {
    /** Bestehendes, globales Topic: Neue Katalogeinträge betreffen alle. */
    const val NEW_APP = "app_updates"

    /**
     * Muss [updateTopicFor] in `firebase/functions/index.js` entsprechen.
     * Base64url ist als FCM-Topicbestandteil zulässig und bewahrt auch einen
     * ungewöhnlichen, aber gültigen Paketnamen eindeutig.
     */
    fun updateTopicFor(packageName: String): String? {
        val normalized = packageName.trim()
        if (normalized.isEmpty()) return null
        val encoded = Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(normalized.toByteArray(Charsets.UTF_8))
        return "app_update_$encoded"
    }
}
