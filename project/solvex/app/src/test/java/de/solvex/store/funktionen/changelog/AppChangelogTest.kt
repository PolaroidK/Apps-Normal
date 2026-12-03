package de.solvex.store.funktionen.changelog

import de.solvex.store.domain.model.*
import org.junit.Assert.assertEquals
import org.junit.Test

class AppChangelogTest {
    @Test fun hidesFormerWatchEntries() {
        val watch = "24.11.2026 · Watch-Version 2.6 (Build 32)\n- Uhr wurde verbessert."
        val phone = "24.11.2026 · Version 2.6 (Build 32)\n- Handy wurde verbessert.\n- Zweiter Punkt."
        val oldPhone = "23.11.2026 · Version 2.5 (Build 31)\n- Frühere Änderung."
        val app = AppModel(apkUrl = "phone", changelog = listOf(watch, phone, oldPhone).joinToString("\r\n\r\n"))

        assertEquals("$phone\n\n$oldPhone", app.phoneChangelog())
        assertEquals("", app.copy(changelog = watch).phoneChangelog())
    }
}
