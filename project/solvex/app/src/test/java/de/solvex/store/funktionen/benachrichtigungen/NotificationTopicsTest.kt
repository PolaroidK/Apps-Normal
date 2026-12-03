package de.solvex.store.funktionen.benachrichtigungen

import de.solvex.store.service.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationTopicsTest {
    @Test
    fun updateTopicIsStableAndFcmSafe() {
        assertEquals(
            "app_update_ZGUuc29sdmV4LnN0b3Jl",
            NotificationTopics.updateTopicFor("de.solvex.store")
        )
    }

    @Test
    fun blankPackageHasNoUpdateTopic() {
        assertNull(NotificationTopics.updateTopicFor("  "))
    }
}
