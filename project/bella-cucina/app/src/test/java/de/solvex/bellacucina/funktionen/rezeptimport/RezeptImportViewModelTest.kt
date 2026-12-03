package de.solvex.bellacucina.funktionen.rezeptimport

import de.solvex.bellacucina.ui.viewmodels.*
import de.solvex.bellacucina.data.ImportRepository
import de.solvex.bellacucina.data.RezeptImportDaten
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*

@OptIn(ExperimentalCoroutinesApi::class)
class RezeptImportViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun vorbereiten() { Dispatchers.setMain(dispatcher) }
    @After fun aufraeumen() { Dispatchers.resetMain() }

    @Test fun ladefehlerWirdAngezeigtUndAktionenBleibenMoeglich() = runTest(dispatcher) {
        val fake = FakeImport().apply { ladefehler = true }
        val vm = RezeptImportViewModel(fake)
        runCurrent()
        assertEquals("Keine Verbindung", vm.fehler)
        assertTrue(vm.bereit)
        assertFalse(vm.laeuft)
    }

    @Test fun doppelklickStartetNurEineErkennung() = runTest(dispatcher) {
        val fake = FakeImport().apply { erkennung = CompletableDeferred() }
        val vm = RezeptImportViewModel(fake)
        runCurrent()
        vm.erkennen(RezeptImportDaten.Quelle.Adresse("https://example.com"))
        vm.erkennen(RezeptImportDaten.Quelle.Adresse("https://example.com"))
        runCurrent()
        assertEquals(1, fake.erkennungen)
        assertTrue(vm.laeuft)
        fake.erkennung!!.complete(fake.ergebnis)
        runCurrent()
        assertEquals(fake.ergebnis, vm.ergebnis)
        assertFalse(vm.laeuft)
    }

    @Test fun kontowechselVerwirftAlteErkennungUndPrivateEingaben() = runTest(dispatcher) {
        val fake = FakeImport().apply { erkennung = CompletableDeferred() }
        val vm = RezeptImportViewModel(fake)
        runCurrent()
        vm.vNotiz = "Privat"
        vm.erkennen(RezeptImportDaten.Quelle.Adresse("https://example.com"))
        runCurrent()
        fake.konto.value = ImportRepository.Konto("partner", false)
        runCurrent()
        fake.erkennung!!.complete(fake.ergebnis)
        runCurrent()
        assertNull(vm.ergebnis)
        assertEquals("", vm.vNotiz)
        assertFalse(vm.istImporteur)
        assertFalse(vm.laeuft)
        assertNull(vm.fehler)
    }

    @Test fun verlassenBrichtAbOhneFehlermeldungOderNachtraeglichesErgebnis() = runTest(dispatcher) {
        val fake = FakeImport().apply { erkennung = CompletableDeferred() }
        val vm = RezeptImportViewModel(fake)
        runCurrent()
        vm.erkennen(RezeptImportDaten.Quelle.Adresse("https://example.com"))
        runCurrent()
        vm.verlassen()
        fake.erkennung!!.complete(fake.ergebnis)
        runCurrent()
        assertNull(vm.ergebnis)
        assertNull(vm.fehler)
        assertFalse(vm.laeuft)
    }

    @Test fun speicherfehlerErhaeltPruefergebnisUndErlaubtWiederholung() = runTest(dispatcher) {
        val fake = FakeImport()
        val vm = RezeptImportViewModel(fake)
        runCurrent()
        vm.erkennen(RezeptImportDaten.Quelle.Adresse("https://example.com"))
        runCurrent()
        fake.schreibfehler = true
        vm.speichern(fake.ergebnis.rezept)
        runCurrent()
        assertNull(vm.gespeichert)
        assertNotNull(vm.fehler)
        assertEquals(fake.ergebnis, vm.ergebnis)
        fake.schreibfehler = false
        vm.speichern(fake.ergebnis.rezept)
        runCurrent()
        assertTrue(vm.gespeichert!!.contains("42"))
        vm.speichern(fake.ergebnis.rezept)
        runCurrent()
        assertEquals(2, fake.speicherungen)
    }

    @Test fun fehlgeschlagenerVorschlagErhaeltEingabenUndAbmeldungSperrtAktionen() = runTest(dispatcher) {
        val fake = FakeImport().apply { schreibfehler = true }
        val vm = RezeptImportViewModel(fake)
        runCurrent()
        vm.vName = "Suppe"
        vm.vorschlagen()
        runCurrent()
        assertEquals("Suppe", vm.vName)
        assertNotNull(vm.fehler)
        fake.konto.value = null
        runCurrent()
        vm.vorschlagen()
        runCurrent()
        assertFalse(vm.bereit)
        assertEquals(1, fake.vorschlagsversuche)
    }

    @Test fun moderationFehlerWirdAngezeigtStattCoroutineAbsturz() = runTest(dispatcher) {
        val fake = FakeImport().apply { schreibfehler = true }
        val vm = RezeptImportViewModel(fake)
        runCurrent()
        vm.vorschlagBearbeiten("1", ImportRepository.VorschlagAktion.ABLEHNEN)
        runCurrent()
        assertNotNull(vm.fehler)
        assertFalse(vm.laeuft)
    }

    @Test fun erneutesOeffnenLaedtVorschlaegeNeu() = runTest(dispatcher) {
        val fake = FakeImport().apply { ladefehler = true }
        val vm = RezeptImportViewModel(fake)
        runCurrent()
        assertNotNull(vm.fehler)
        vm.verlassen()
        fake.ladefehler = false
        vm.starten()
        runCurrent()
        assertTrue(vm.bereit)
        assertNull(vm.fehler)
        assertEquals(2, fake.ladevorgaenge)
    }

    private class FakeImport : ImportRepository {
        override val konto = MutableStateFlow<ImportRepository.Konto?>(ImportRepository.Konto("owner", true))
        var ladefehler = false
        var schreibfehler = false
        var erkennungen = 0
        var speicherungen = 0
        var vorschlagsversuche = 0
        var ladevorgaenge = 0
        var erkennung: CompletableDeferred<RezeptImportDaten.Ergebnis>? = null
        val ergebnis = RezeptImportDaten.Ergebnis(
            RezeptImportDaten.ErkanntesRezept("Suppe", listOf("Suppen"), 2, "20 Min", "Einfach",
                listOf(RezeptImportDaten.Zutatengruppe("", listOf("1 l Wasser"))), listOf("Kochen"), emptyList(), ""),
            emptyList(), emptyList(), 0, 0, null, null, null
        )
        override suspend fun kategorien() = listOf("Suppen")
        override suspend fun vorschlaege(istImporteur: Boolean): List<RezeptImportDaten.Vorschlag> {
            ladevorgaenge++
            if (ladefehler) error("Keine Verbindung")
            return emptyList()
        }
        override suspend fun erkennen(quelle: RezeptImportDaten.Quelle, kategorien: List<String>): RezeptImportDaten.Ergebnis {
            erkennungen++
            return erkennung?.await() ?: ergebnis
        }
        override suspend fun speichern(rezept: RezeptImportDaten.ErkanntesRezept, bild: ByteArray?): Int {
            speicherungen++
            if (schreibfehler) error("Speichern fehlgeschlagen")
            return 42
        }
        override suspend fun vorschlagen(name: String, adresse: String, notiz: String) {
            vorschlagsversuche++
            if (schreibfehler) error("Senden fehlgeschlagen")
        }
        override suspend fun vorschlagBearbeiten(id: String, aktion: ImportRepository.VorschlagAktion) {
            if (schreibfehler) error("Bearbeiten fehlgeschlagen")
        }
        override suspend fun kategorieSpeichern(name: String) = Unit
    }
}
