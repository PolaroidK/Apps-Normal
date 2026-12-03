package de.solvex.store.funktionen.konto

import de.solvex.store.domain.model.*
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserModelTest {

    @Test
    fun `admin role grants admin status`() {
        assertTrue(UserModel(role = "admin").isAdmin)
    }

    @Test
    fun `non admin roles do not grant admin status`() {
        assertFalse(UserModel(role = "user").isAdmin)
        assertFalse(UserModel(role = "publisher").isAdmin)
        assertFalse(UserModel(role = "Admin").isAdmin)
    }
}
