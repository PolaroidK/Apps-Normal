package de.solvex.bellacucina.funktionen.rezeptdetail

import de.solvex.bellacucina.ui.viewmodels.*
import de.solvex.bellacucina.data.FavoritenZugriff
import de.solvex.bellacucina.data.Rezept
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeDetailViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private fun rezept(id: Int) = Rezept(id, "Suppe", emptyList(), 2, "", "", emptyList(), emptyList())
    @Before fun vorbereiten() { Dispatchers.setMain(dispatcher) }
    @After fun aufraeumen() { Dispatchers.resetMain() }

    @Test fun portionswahlBegrenztUndBleibtBeiOnlineAenderungenKonsistent() = runTest(dispatcher) {
        val original = rezept(1).copy(zutaten = listOf("100 g Mehl"))
        val vm = RecipeDetailViewModel(FakeFavoriten(), original)
        vm.aenderePortionen(-100)
        assertEquals(1, vm.portionen)
        assertEquals(listOf("50 g Mehl"), vm.angepasstesRezept.zutaten)
        vm.aktualisiereRezept(original.copy(portionen = 4, zutaten = listOf("400 g Mehl")))
        assertEquals(1, vm.portionen)
        assertEquals(listOf("100 g Mehl"), vm.angepasstesRezept.zutaten)
        vm.aenderePortionen(Int.MAX_VALUE)
        assertEquals(9999, vm.portionen)
        val unverstellt = RecipeDetailViewModel(FakeFavoriten(), original)
        unverstellt.aktualisiereRezept(original.copy(portionen = 6))
        assertEquals(6, unverstellt.portionen)
    }

    @Test fun speicherfehlerNimmtOptimistischeAnzeigeZurueck() = runTest(dispatcher) {
        val fake = FakeFavoriten().apply { schreibfehler = true }
        val vm = RecipeDetailViewModel(fake, rezept(1))
        runCurrent()
        vm.toggleFavorite()
        assertTrue(vm.isFavorite)
        runCurrent()
        assertFalse(vm.isFavorite)
        assertNotNull(vm.fehler)
        fake.schreibfehler = false
        vm.toggleFavorite()
        runCurrent()
        assertTrue(vm.isFavorite)
    }

    @Test fun ladefehlerErzeugtMeldung() = runTest(dispatcher) {
        val vm = RecipeDetailViewModel(FakeFavoriten().apply { lesefehler = true }, rezept(1))
        runCurrent()
        assertNotNull(vm.fehler)
    }

    @Test fun partnerAendertDasselbeRezeptVorDemKlick() = runTest(dispatcher) {
        val fake = FakeFavoriten()
        val vm = RecipeDetailViewModel(fake, rezept(1))
        runCurrent()
        // Der Partner setzt das Herz, bevor dessen Listener die Oberfläche erreicht.
        fake.ids.add(1)
        vm.toggleFavorite()
        runCurrent()
        assertTrue(vm.isFavorite)
        assertTrue(fake.ids.contains(1))
        fake.ids.remove(1)
        vm.aktualisiereFavorit()
        runCurrent()
        assertFalse(vm.isFavorite)
    }

    @Test fun zweiPartnerBehaltenUnterschiedlicheFavoritenUndDoppelklickWirdGebremst() = runTest(dispatcher) {
        val fake = FakeFavoriten().apply { freigabe = CompletableDeferred() }
        val eins = RecipeDetailViewModel(fake, rezept(1))
        val zwei = RecipeDetailViewModel(fake, rezept(2))
        runCurrent()
        eins.toggleFavorite()
        eins.toggleFavorite()
        zwei.toggleFavorite()
        runCurrent()
        assertEquals(2, fake.schreibversuche)
        fake.freigabe!!.complete(Unit)
        runCurrent()
        assertEquals(setOf(1, 2), fake.ids)
    }

    private class FakeFavoriten : FavoritenZugriff {
        val ids = mutableSetOf<Int>()
        var schreibfehler = false
        var lesefehler = false
        var schreibversuche = 0
        var freigabe: CompletableDeferred<Unit>? = null
        override suspend fun istFavorit(rezeptId: Int): Boolean {
            if (lesefehler) error("Offline")
            return rezeptId in ids
        }
        override suspend fun setzeFavorit(rezeptId: Int, aktiv: Boolean) {
            schreibversuche++
            freigabe?.await()
            if (schreibfehler) error("Offline")
            if (aktiv) ids.add(rezeptId) else ids.remove(rezeptId)
        }
    }
}
