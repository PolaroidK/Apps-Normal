package de.solvex.bellacucina.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import de.solvex.bellacucina.data.Datenzugang
import de.solvex.bellacucina.data.KontoRepository
import de.solvex.bellacucina.ui.components.AppHintergrund
import de.solvex.bellacucina.ui.components.BottomNavigationBar
import de.solvex.bellacucina.ui.viewmodels.MainViewModel
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.platform.LocalContext
import de.solvex.bellacucina.privacy.PrivacyAcknowledgementGate
import de.solvex.bellacucina.privacy.PrivacyScreen

@Composable
fun BellaCucinaApp(
    datenzugang: Datenzugang,
    viewModel: MainViewModel = viewModel(factory = MainViewModel.Factory(datenzugang.rezepte)),
    timerOeffnen: Int = 0
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    LaunchedEffect(timerOeffnen) {
        if (timerOeffnen > 0) viewModel.navigateTo(Bildschirm.TIMER)
    }

    val privacyRepository = datenzugang.datenschutz
    val datenschutzBestaetigt by privacyRepository.acknowledged.collectAsState()
    var angemeldeteKennung by remember { mutableStateOf(KontoRepository.angemeldet?.uid) }
    var zeigeDatenschutzErklaerung by remember { mutableStateOf(false) }

    LaunchedEffect(angemeldeteKennung) {
        angemeldeteKennung?.let { privacyRepository.syncWithAccount(it) }
    }

    // Bestehende Konten wurden beim Anlegen noch nicht informiert. Einmalig,
    // nur bestaetigbar, ohne Ablehnen-Knopf: Es gibt nichts abzulehnen, und
    // niemand soll Daten verlieren.
    if (angemeldeteKennung != null && !datenschutzBestaetigt) {
        PrivacyAcknowledgementGate(
            visible = true,
            onPrivacyClick = { zeigeDatenschutzErklaerung = true },
            onAcknowledge = {
                scope.launch { privacyRepository.acknowledge(angemeldeteKennung) }
            }
        )
    }

    if (zeigeDatenschutzErklaerung) {
        PrivacyScreen(onBack = { zeigeDatenschutzErklaerung = false })
        return
    }

    var haushalt by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) {
        val abmelden = KontoRepository.beobachteAnmeldung { angemeldeteKennung = it?.uid }
        onDispose { abmelden() }
    }
    DisposableEffect(angemeldeteKennung) {
        haushalt = null
        val listener = angemeldeteKennung?.let { uid ->
            KontoRepository.beobachteHaushalt(uid) { haushalt = it }
        }
        onDispose { listener?.remove() }
    }
    var beobachtetesZiel by remember { mutableStateOf<Pair<String, String?>?>(null) }
    LaunchedEffect(angemeldeteKennung, haushalt) {
        val uid = angemeldeteKennung ?: return@LaunchedEffect
        val ziel = uid to haushalt
        if (beobachtetesZiel != null && beobachtetesZiel != ziel) {
            datenzugang.favoriten.uebernimm(emptyList())
            viewModel.favoritenGeaendert()
        }
        beobachtetesZiel = ziel
        try {
            val listener = datenzugang.favoriten.beobachte(uid) { viewModel.favoritenGeaendert() }
            try { awaitCancellation() } finally { listener.remove() }
        } catch (abbruch: kotlinx.coroutines.CancellationException) {
            throw abbruch
        } catch (_: Exception) {
            snackbarHostState.showSnackbar("Favoriten konnten nicht geladen werden. Bitte Verbindung prüfen.")
        }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, viewModel) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            viewModel.beobachteRezepte()
        }
    }
    CompositionLocalProvider(de.solvex.bellacucina.ui.components.LocalRezeptBilder provides datenzugang.bilder) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Transparent,
        bottomBar = {
            BottomNavigationBar(
                aktuellerBildschirm = viewModel.currentScreen,
                onNavigate = { viewModel.navigateTo(it) },
                onHomeClick = { viewModel.nachHause() }
            )
        }
    ) { padding ->
        AppHintergrund {
            BackHandler(
                enabled = (viewModel.currentScreen != Bildschirm.START && viewModel.currentScreen != Bildschirm.SPLASH) || viewModel.searchQuery.isNotEmpty()
            ) {
                viewModel.zurueck()
            }

            BellaCucinaNavHost(
                viewModel = viewModel,
                datenzugang = datenzugang,
                snackbarHostState = snackbarHostState,
                onPrivacyAcknowledged = {
                    scope.launch { privacyRepository.acknowledge(KontoRepository.angemeldet?.uid) }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .widthIn(max = 800.dp)
                    .align(Alignment.TopCenter)
            )
        }
    }
    }
}
