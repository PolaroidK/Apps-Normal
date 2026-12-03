package de.solvex.store.funktionen.updates

import de.solvex.store.domain.model.*
import de.solvex.store.domain.model.UpdateRequest.State
import org.junit.Assert.*
import org.junit.Test

class UpdateRequestTest {
    private fun request(name: String, state: State = State.READY, created: Long = 1) =
        UpdateRequest(name, name, 12, 1, created, state)

    @Test fun installedOldVersionDoesNotFinishUpdate() {
        assertFalse(request("a").isComplete(11))
        assertFalse(request("a").isComplete(-1))
        assertTrue(request("a").isComplete(12))
        assertTrue(request("a").isComplete(13))
        assertFalse(request("a").copy(versionCode = 0).isComplete(0))
    }

    @Test fun queueWaitsForInstallation() {
        assertNull(UpdateRequest.nextReady(listOf(request("a", State.INSTALLING), request("b")), "store"))
    }

    @Test fun queueWaitsForConfirmation() {
        assertNull(UpdateRequest.nextReady(listOf(request("a", State.CONFIRMATION), request("b")), "store"))
    }

    @Test fun cancelledOrFailedUpdateDoesNotRestartAutomatically() {
        assertEquals("b", UpdateRequest.nextReady(listOf(request("a", State.ERROR), request("b")), "store")?.packageName)
        assertNull(UpdateRequest.nextReady(listOf(request("a", State.ERROR)), "store"))
    }

    @Test fun queueUsesOriginalRequestOrder() {
        assertEquals("b", UpdateRequest.nextReady(listOf(request("a", created = 2), request("b")), "store")?.packageName)
    }

    @Test fun selfUpdateRunsAfterOtherApps() {
        assertEquals("a", UpdateRequest.nextReady(listOf(request("store"), request("a", created = 2)), "store")?.packageName)
    }

    @Test fun selfUpdateWaitsForOutstandingDownloads() {
        assertNull(UpdateRequest.nextReady(listOf(request("store"), request("a", State.DOWNLOADING)), "store"))
        assertEquals("store", UpdateRequest.nextReady(listOf(request("store"), request("a", State.ERROR)), "store")?.packageName)
    }

    @Test fun missingPermissionDoesNotStartInstallation() {
        assertNull(UpdateRequest.nextReady(listOf(request("a", State.PERMISSION)), "store"))
    }
}
