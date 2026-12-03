package de.solvex.store.funktionen.konto

import de.solvex.store.ui.auth.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GreetingNameTest {

    @Test
    fun `uses first part of common email names`() {
        assertEquals("Alex", greetingNameFromEmail("alex.muster@example.de"))
        assertEquals("Yves", greetingNameFromEmail("yves_klewer@example.de"))
    }

    @Test
    fun `removes plus suffix and digits`() {
        assertEquals("Alex", greetingNameFromEmail("alex93+store@example.de"))
    }

    @Test
    fun `keeps neutral header for unusable addresses`() {
        assertNull(greetingNameFromEmail(null))
        assertNull(greetingNameFromEmail("1@example.de"))
    }
}
