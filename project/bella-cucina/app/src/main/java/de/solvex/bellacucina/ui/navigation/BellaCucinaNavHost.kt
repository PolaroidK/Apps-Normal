package de.solvex.bellacucina.ui.navigation

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import de.solvex.bellacucina.data.Datenzugang
import de.solvex.bellacucina.ui.screens.*
import de.solvex.bellacucina.ui.viewmodels.MainViewModel
import kotlinx.coroutines.launch

@Composable
fun BellaCucinaNavHost(
    viewModel: MainViewModel,
    datenzugang: Datenzugang,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    onPrivacyAcknowledged: () -> Unit = {}
) {
    val kategorienListState = rememberLazyListState()
    val anKorbi = rememberKorbiUebergabe(snackbarHostState)

    val gefilterteRezepte = if (viewModel.searchQuery.isBlank()) {
        viewModel.recipeList
    } else {
        viewModel.allRecipes.filter { it.name.contains(viewModel.searchQuery, ignoreCase = true) }
    }

    AnimatedContent(
        targetState = viewModel.currentScreen to viewModel.selectedRecipe?.id,
        modifier = modifier,
        label = "ScreenTransition",
        transitionSpec = {
            (fadeIn(animationSpec = tween(300, easing = LinearEasing)) +
             scaleIn(initialScale = 0.98f, animationSpec = tween(300)))
                .togetherWith(fadeOut(animationSpec = tween(250, easing = LinearEasing)))
        }
    ) { (screen, _) ->
        when (screen) {
            Bildschirm.SPLASH -> {
                SplashScreen()
            }

            Bildschirm.START -> {
                StartScreen(
                    searchQuery = viewModel.searchQuery,
                    onSearchQueryChange = { viewModel.searchQuery = it },
                    gefilterteRezepte = gefilterteRezepte,
                    onRezeptClick = { viewModel.openRecipe(it) },
                    onAlleSuchergebnisseAnzeigen = {
                        viewModel.recipeList = gefilterteRezepte
                        viewModel.navigateTo(Bildschirm.REZEPTE)
                    },
                    onKategorieStart = { viewModel.navigateTo(Bildschirm.KATEGORIEN) },
                    onRezepteEntdecken = {
                        viewModel.recipeList = viewModel.allRecipes
                        viewModel.navigateTo(Bildschirm.REZEPTE)
                    },
                    onZufallsRezept = {
                        if (viewModel.allRecipes.isNotEmpty()) {
                            viewModel.recipeList = viewModel.allRecipes
                            viewModel.openRecipe(viewModel.allRecipes.random(), "Wie wäre es heute mit …?")
                        }
                    },
                    onRezeptHinzufuegen = { viewModel.navigateTo(Bildschirm.REZEPT_IMPORT) }
                )
            }

            Bildschirm.KATEGORIEN -> {
                KategorieScreen(
                    kategorien = viewModel.categories,
                    listState = kategorienListState
                ) { kategorie -> viewModel.zeigeKategorie(kategorie) }
            }

            Bildschirm.REZEPTE -> {
                RezeptListeScreen(
                    rezepte = if (viewModel.searchQuery.isBlank()) viewModel.recipeList else gefilterteRezepte
                ) { rezept ->
                    viewModel.openRecipe(rezept)
                }
            }

            Bildschirm.REZEPTKARTE -> {
                viewModel.selectedRecipe?.let { rezept ->
                    val swipeRezepte = gefilterteRezepte.ifEmpty { listOf(rezept) }
                    RezeptKarteScreen(
                        rezept = rezept,
                        onKorbiZutaten = anKorbi,
                        favoritenStand = viewModel.favoritenStand,
                        // Das ViewModel wird hier gebaut und nicht im Bildschirm:
                        // so kennt der Bildschirm den Datenzugang nicht und lässt
                        // sich mit erfundenen Daten rendern - etwa für die
                        // Store-Screenshots.
                        viewModel = androidx.lifecycle.viewmodel.compose.viewModel(
                            key = rezept.id.toString(),
                            factory = de.solvex.bellacucina.ui.viewmodels
                                .RecipeDetailViewModel.Factory(
                                    datenzugang.favoriten, rezept
                                )
                        ),
                        überschrift = viewModel.cardTitle,
                        onSwipeLinks = {
                            val index = swipeRezepte.indexOfFirst { it.id == rezept.id }
                            val next = if (index < swipeRezepte.lastIndex) index + 1 else 0
                            viewModel.selectedRecipe = swipeRezepte[next]
                        },
                        onSwipeRechts = {
                            val index = swipeRezepte.indexOfFirst { it.id == rezept.id }
                            val prev = if (index > 0) index - 1 else swipeRezepte.lastIndex
                            viewModel.selectedRecipe = swipeRezepte[prev]
                        },
                        onKochmodusStarten = { angepasst ->
                            viewModel.kochRezept = angepasst
                            viewModel.navigateTo(Bildschirm.KOCHMODUS)
                        }
                    )
                }
            }

            Bildschirm.FAVORITEN -> {
                // An favoritenStand gebunden: der Beobachter in BellaCucinaApp zählt
                // ihn hoch, wenn die Favoriten von außen geändert wurden (WebApp,
                // zweites Gerät). Ohne die Bindung bliebe die Liste bis zum
                // Bildschirmwechsel stehen.
                val favoriten by produceState(
                    initialValue = emptyList<de.solvex.bellacucina.data.Rezept>(),
                    key1 = viewModel.favoritenStand
                ) {
                    value = datenzugang.favoriten.favoriten()
                }
                FavoritenScreen(rezepte = favoriten) {
                    viewModel.openRecipe(it)
                }
            }

            Bildschirm.REZEPT_IMPORT -> {
                val bereich = rememberCoroutineScope()
                RezeptImportScreen(
                    viewModel = androidx.lifecycle.viewmodel.compose.viewModel(
                        factory = de.solvex.bellacucina.ui.viewmodels.RezeptImportViewModel.Factory(datenzugang.rezeptImport)
                    ),
                    snackbarHostState = snackbarHostState,
                    onFertig = {
                        // Das neue Rezept liegt in Firestore; die App liest aber aus
                        // ihrer lokalen Datenbank. Ohne diesen Abgleich wäre es erst
                        // nach einem Neustart zu sehen.
                        bereich.launch {
                            datenzugang.rezepte.synchronisiere()
                            viewModel.ladeAusDatenbank()
                            viewModel.navigateTo(Bildschirm.START)
                        }
                    }
                )
            }

            Bildschirm.IMPRESSUM -> {
                ImpressumScreen(
                    offlineBestand = viewModel.offlineBestand,
                    datenzugang = datenzugang,
                    snackbarHostState = snackbarHostState,
                    onSyncDone = {
                        viewModel.ladeAusDatenbank()
                    },
                    onPrivacyAcknowledged = onPrivacyAcknowledged
                )
            }

            Bildschirm.KOCHMODUS -> {
                viewModel.selectedRecipe?.let { rezept ->
                    KochmodusScreen(
                        rezept = viewModel.kochRezept ?: rezept,
                        onBeenden = { viewModel.zurueck() },
                        timerViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
                            factory = de.solvex.bellacucina.ui.viewmodels.KochTimerViewModel.Factory(datenzugang.kochTimer)
                        )
                    )
                }
            }
            Bildschirm.TIMER -> KochTimerScreen(
                timerViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
                    factory = de.solvex.bellacucina.ui.viewmodels.KochTimerViewModel.Factory(datenzugang.kochTimer)
                ),
                onBeenden = { viewModel.zurueck() }
            )
        }
    }
}
