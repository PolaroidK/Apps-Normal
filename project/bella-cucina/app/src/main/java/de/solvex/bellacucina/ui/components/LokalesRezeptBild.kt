package de.solvex.bellacucina.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import coil.request.CachePolicy
import coil.request.ImageRequest
import de.solvex.bellacucina.data.Rezept
import de.solvex.bellacucina.data.RezeptBildRepository
import kotlinx.coroutines.flow.flowOf

/** DI am UI-Rand. Bildabfragen gehen nur an das Repository, nie an eine Online-URL. */
val LocalRezeptBilder = staticCompositionLocalOf<RezeptBildRepository?> { null }

@Composable
fun lokalesRezeptBild(rezept: Rezept): ImageRequest {
    val repository = LocalRezeptBilder.current
    val quelle = remember(repository, rezept.id) { repository?.beobachte(rezept.id) ?: flowOf(null) }
    val bild by quelle.collectAsState(initial = null)
    return ImageRequest.Builder(LocalContext.current)
        .data(bild?.daten)
        .memoryCacheKey(bild?.let { "rezept-${rezept.id}-${it.schluessel}" })
        .diskCachePolicy(CachePolicy.DISABLED)
        .memoryCachePolicy(CachePolicy.ENABLED)
        .crossfade(false)
        .build()
}
