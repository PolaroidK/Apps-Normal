package de.solvex.store.funktionen.aktualisierung

import de.solvex.store.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class RefreshPolicyTest {
    @Test fun initialCheckAndFiveMinuteBoundary() {
        val policy = RefreshPolicy()
        assertTrue(policy.isDue(1000))
        policy.recordSuccess(1000)
        assertFalse(policy.isDue(300999))
        assertTrue(policy.isDue(301000))
    }
    @Test fun onlySuccessfulChecksMoveTheWindow() {
        val policy = RefreshPolicy()
        assertTrue(policy.isDue(1000))
        assertTrue(policy.isDue(2000))
        policy.recordSuccess(2000)
        policy.recordSuccess(100000)
        assertFalse(policy.isDue(399999))
        assertTrue(policy.isDue(400000))
    }
}
