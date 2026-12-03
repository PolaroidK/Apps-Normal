package de.solvex.store.funktionen.wartung

import de.solvex.store.data.*
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MaintenanceAccessTest {
    @Test
    fun selectedAccountBypassesMaintenance() {
        val uid = "selected-admin"

        assertTrue(hasMaintenanceAccess(uid, setOf(maintenanceAdminHash(uid))))
    }

    @Test
    fun otherOrSignedOutAccountRemainsBlocked() {
        val hashes = setOf(maintenanceAdminHash("selected-admin"))

        assertFalse(hasMaintenanceAccess("other-admin", hashes))
        assertFalse(hasMaintenanceAccess(null, hashes))
    }
}
