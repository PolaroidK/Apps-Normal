package de.solvex.bellacucina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import de.solvex.bellacucina.data.Mengenart
import de.solvex.bellacucina.data.Rezept
import de.solvex.bellacucina.data.kategorieAnzeigename
import de.solvex.bellacucina.data.mengenart
import de.solvex.bellacucina.ui.theme.BrandInk
import de.solvex.bellacucina.ui.theme.BrandSurfaceMuted

import androidx.compose.material.icons.filled.*
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import de.solvex.bellacucina.R
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.ui.text.font.FontStyle
import de.solvex.bellacucina.ui.theme.*

@Composable
fun RecipeZutatenList(
    zutaten: List<String>,
    onKorbiZutaten: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(text = "Zutaten", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = BrandInk)
        Text("Mit + an Korbi übergeben", fontSize = 13.sp, color = BrandPrimary)
        val uebertragbareZutaten = zutaten.filter {
            it.isNotBlank() && !it.trimStart().startsWith("[[GRUPPE]]")
        }
        Button(
            onClick = { onKorbiZutaten(uebertragbareZutaten) },
            enabled = uebertragbareZutaten.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary, contentColor = BrandSurface)
        ) {
            Text("Alle Zutaten an Korbi senden", textAlign = TextAlign.Center)
        }
        Spacer(modifier = Modifier.height(10.dp))
        zutaten.forEach { zutat ->
            if (zutat.isBlank()) return@forEach
            if (zutat.trimStart().startsWith("[[GRUPPE]]")) {
                Text(
                    text = zutat.trimStart().removePrefix("[[GRUPPE]]").trim(),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrandPrimary,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp)
                )
                return@forEach
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "• $zutat", fontSize = 18.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { onKorbiZutaten(listOf(zutat)) }) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "$zutat an Korbi übergeben",
                        tint = BrandPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun RecipePreparationSteps(steps: List<String>, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(text = "Zubereitung", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = BrandInk)
        Spacer(modifier = Modifier.height(20.dp))
        steps.forEachIndexed { index, schritt ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.Top) {
                Text(
                    text = "${index + 1}.",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrandPrimary,
                    modifier = Modifier.width(35.dp),
                    lineHeight = 32.sp
                )
                Text(text = schritt, fontSize = 18.sp, lineHeight = 32.sp, color = BrandInk, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun RecipeImageCard(rezept: Rezept, modifier: Modifier = Modifier) {
    Card(
        shape = RoundedCornerShape(24.dp),
        modifier = modifier.fillMaxWidth().aspectRatio(1.25f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BrandSurfaceMuted.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center
        ) {
            SubcomposeAsyncImage(
                model = de.solvex.bellacucina.ui.components.lokalesRezeptBild(rezept),
                loading = {
                    Box(modifier = Modifier.fillMaxSize().background(BrandSurfaceMuted.copy(alpha = 0.5f)))
                },
                error = {
                    Box(modifier = Modifier.fillMaxSize().background(BrandSurfaceMuted), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Image, null, tint = BrandInk.copy(alpha = 0.1f), modifier = Modifier.size(48.dp))
                    }
                },
                contentDescription = rezept.name,
                modifier = Modifier.fillMaxSize(),
                // Crop statt Fit: das Bild füllt die Karte aus, statt mit Rändern
                // darin zu schwimmen. Rezeptbilder haben alle möglichen
                // Seitenverhältnisse - bei Fit blieb der Kartenhintergrund als
                // graue Fläche ringsum sichtbar. Das Gericht steht auf diesen
                // Bildern mittig, ein beschnittener Rand kostet nichts. Dieselbe
                // Wahl wie in der WebApp (object-fit: cover).
                contentScale = ContentScale.Crop
            )
        }
    }
}

@Composable
fun RecipeTitle(name: String, modifier: Modifier = Modifier) {
    val windowWidth = LocalWindowInfo.current.containerSize.width
    val screenWidth = with(LocalDensity.current) { windowWidth.toDp().value }
    val baseFontSize = if (screenWidth < 360) 28.sp else 34.sp
    val titleFontSize = when {
        name.length > 40 -> (baseFontSize.value * 0.6f).sp
        name.length > 25 -> (baseFontSize.value * 0.8f).sp
        else -> baseFontSize
    }

    Text(
        text = name,
        fontSize = titleFontSize,
        lineHeight = (titleFontSize.value * 1.25f).sp,
        fontWeight = FontWeight.Bold,
        color = BrandInk,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun RecipeInfoGrid(rezept: Rezept, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val art = mengenart(rezept.kategorien)
            RecipeDetailItem(
                icon = getMengenIcon(art),
                text = "${rezept.portionen}",
                iconBeschreibung = art.wort(rezept.portionen)
            )
            Spacer(modifier = Modifier.width(24.dp))
            Box(modifier = Modifier.width(1.dp).height(20.dp).background(BrandAccent))
            Spacer(modifier = Modifier.width(24.dp))
            RecipeDetailItem(Icons.Default.Schedule, rezept.zeit, iconBeschreibung = "Zubereitungszeit")
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val catIcon = kategorieSymbol(rezept.kategorien)
            Box(modifier = Modifier.weight(1f, fill = false)) {
                val displayCat = rezept.kategorien.firstOrNull()
                    ?.let(::kategorieAnzeigename) ?: ""
                RecipeDetailItem(catIcon, displayCat)
            }
            Spacer(modifier = Modifier.width(24.dp))
            Box(modifier = Modifier.width(1.dp).height(20.dp).background(BrandAccent))
            Spacer(modifier = Modifier.width(24.dp))
            DifficultyMeter(rezept.schwierigkeit)
        }
    }
}

@Composable
fun RecipeTip(tipps: String, modifier: Modifier = Modifier) {
    Surface(
        color = BrandTipSurface.copy(alpha = 0.8f),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Default.Lightbulb, null, tint = BrandWarning, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text("Profi-Tipp", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BrandWarning)
                Spacer(modifier = Modifier.height(4.dp))
                Text(tipps, fontSize = 15.sp, lineHeight = 22.sp, color = BrandInk)
            }
        }
    }
}

@Composable
fun RecipeActions(
    favorit: Boolean,
    onKochmodus: () -> Unit,
    onToggleFavorit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = onKochmodus,
            colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary),
            shape = RoundedCornerShape(16.dp),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Kochmodus", fontSize = 16.sp)
        }

        Spacer(modifier = Modifier.width(20.dp))

        FilledTonalIconButton(
            onClick = onToggleFavorit,
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = if (favorit) BrandAccentSoft else BrandAccent.copy(alpha = 0.3f)
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(
                imageVector = if (favorit) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = null,
                tint = if (favorit) BrandFavorite else BrandPrimary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/**
 * Symbol zur Mengenangabe – ersetzt das frühere Personensymbol.
 *
 * Bei Kuchen und Marmelade zählt `portionen` keine Esser, sondern Stücke
 * beziehungsweise Gläser; siehe [Mengenart]. Nur für [Mengenart.PORTION] bleibt es
 * beim Personensymbol aus dem Material-Satz, deshalb ist der Rückgabetyp `Any` –
 * genau dafür nimmt [RecipeDetailItem] beides an.
 */
private fun getMengenIcon(art: Mengenart): Any = when (art) {
    Mengenart.STUECK -> R.drawable.ic_menge_stueck
    Mengenart.EINMACHGLAS -> R.drawable.ic_menge_glas
    Mengenart.TRINKGLAS -> R.drawable.ic_menge_trinkglas
    Mengenart.PORTION -> Icons.Default.Groups
}


