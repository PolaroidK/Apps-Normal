package de.solvex.wear

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Hält die Vertragswerte fest. Der Test schlägt absichtlich fehl, wenn ein Pfad
 * oder eine Capability umbenannt wird: Beide Apps werden getrennt aktualisiert,
 * eine stille Umbenennung würde bereits installierte Gegenstellen abhängen.
 */
class WearContractTest {

    @Test
    fun `nachrichtenpfade bleiben stabil`() {
        assertEquals("/ping", WearContract.Path.PING)
        assertEquals("/pong", WearContract.Path.PONG)
        assertEquals("/sync_ping", WearContract.Path.SYNC_PING)
        assertEquals("/sync_pong", WearContract.Path.SYNC_PONG)
        assertEquals("/watch_connection_ping", WearContract.Path.WATCH_CONNECTION_PING)
        assertEquals("/watch_connection_pong", WearContract.Path.WATCH_CONNECTION_PONG)
        assertEquals("/watch_apps_request", WearContract.Path.WATCH_APPS_REQUEST)
        assertEquals("/watch_apps_response", WearContract.Path.WATCH_APPS_RESPONSE)
        assertEquals("/transfer_received", WearContract.Path.TRANSFER_RECEIVED)
    }

    @Test
    fun `kanalpfad bleibt stabil`() {
        assertEquals("/apk_transfer", WearContract.CHANNEL_APK_TRANSFER)
    }

    @Test
    fun `capabilities bleiben stabil und spiegeln die Ressourcenwerte`() {
        assertEquals("solvex_phone_app", WearContract.Capability.PHONE_APP)
        assertEquals("solvex_watch_agent", WearContract.Capability.WATCH_AGENT)
    }

    @Test
    fun `jeder pfad beginnt mit einem schraegstrich`() {
        val paths = listOf(
            WearContract.Path.PING,
            WearContract.Path.PONG,
            WearContract.Path.SYNC_PING,
            WearContract.Path.SYNC_PONG,
            WearContract.Path.WATCH_CONNECTION_PING,
            WearContract.Path.WATCH_CONNECTION_PONG,
            WearContract.Path.WATCH_APPS_REQUEST,
            WearContract.Path.WATCH_APPS_RESPONSE,
            WearContract.Path.TRANSFER_RECEIVED,
            WearContract.CHANNEL_APK_TRANSFER
        )
        paths.forEach { assertTrue("Pfad ohne führenden Schrägstrich: $it", it.startsWith("/")) }
        assertEquals("Pfade müssen eindeutig sein", paths.size, paths.toSet().size)
    }
}
