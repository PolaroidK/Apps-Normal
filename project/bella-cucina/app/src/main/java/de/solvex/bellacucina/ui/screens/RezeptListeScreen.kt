package de.solvex.bellacucina.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import de.solvex.bellacucina.R
import de.solvex.bellacucina.data.Rezept
import de.solvex.bellacucina.data.UserNameService
import de.solvex.bellacucina.ui.theme.*

@Composable
fun RezeptListeScreen(
    rezepte: List<Rezept>,
    onRezept: (Rezept) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = if (rezepte.size == 1) "1 Rezept" else "${rezepte.size} Rezepte",
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = BrandInk
        )

        Spacer(modifier = Modifier.height(24.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            items(rezepte) { rezept ->
                RezeptGridItem(rezept = rezept) {
                    onRezept(rezept)
                }
            }
        }
    }
}

@Composable
fun RezeptGridItem(rezept: Rezept, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) { onClick() },
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Bildbereich (oben)
                Box(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxWidth()
                        .background(BrandSurfaceMuted.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    SubcomposeAsyncImage(
                        model = de.solvex.bellacucina.ui.components.lokalesRezeptBild(rezept),
                        loading = {
                            Box(modifier = Modifier.fillMaxSize().background(BrandSurfaceMuted.copy(alpha = 0.3f)), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                            }
                        },
                        error = {
                            Image(
                                painter = painterResource(id = R.drawable.rezeptauswahl_header),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        },
                        contentDescription = rezept.name,
                        modifier = Modifier.fillMaxSize(),
                        // Crop wie in der Detailansicht: in einem Raster aus Kacheln
                        // fällt jede abweichend große Bildfläche auf. Der Fehlerfall
                        // unten nutzt Crop ohnehin schon.
                        contentScale = ContentScale.Crop
                    )

                    // --- NEU: "Hinzugefügt von" Badge (nur in der Favoriten/Liste Ansicht) ---
                    if (!rezept.addedBy.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp),
                            color = Color.Black.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                            text = "Von ${UserNameService.getName(rezept.addedBy)}",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        }
                    }
                }

                // Textbereich (unten)
                Box(
                    modifier = Modifier
                        .weight(0.9f)
                        .fillMaxWidth()
                        .background(BrandPrimary)
                        .padding(horizontal = 10.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = rezept.name,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        fontFamily = PlayfairDisplay,
                        lineHeight = 20.sp
                    )
                }
            }

            // Überlappendes Icon in der Mitte
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (-10).dp)
                    .size(36.dp),
                shape = CircleShape,
                color = BrandPrimary,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val catIcon = when {
                        rezept.kategorien.any { it.lowercase().contains("airfryer") } -> R.drawable.ic_cat_airfryer
                        rezept.kategorien.any { it.lowercase().contains("aufläufe") } -> R.drawable.ic_cat_auflaeufe
                        rezept.kategorien.any { it.lowercase().contains("beilagen") } -> R.drawable.ic_cat_beilagen
                        rezept.kategorien.any { it.lowercase().contains("dessert") || it.lowercase().contains("süß") } -> R.drawable.ic_cat_dessert
                        rezept.kategorien.any { it.lowercase().contains("fleisch") } -> R.drawable.ic_cat_fleisch
                        rezept.kategorien.any { it.lowercase().contains("frühstück") } -> R.drawable.ic_cat_fruehstueck
                        rezept.kategorien.any { it.lowercase().contains("gebäck") || it.lowercase().contains("kuchen") } -> R.drawable.ic_cat_gebaeck
                        rezept.kategorien.any { it.lowercase().contains("marinade") } -> R.drawable.ic_cat_marinaden
                        rezept.kategorien.any { it.lowercase().contains("marmelade") } -> R.drawable.ic_cat_marmelade
                        rezept.kategorien.any { it.lowercase().contains("pasta") || it.lowercase().contains("nudel") } -> R.drawable.ic_cat_pasta
                        rezept.kategorien.any { it.lowercase().contains("salat") } -> R.drawable.ic_cat_salate
                        rezept.kategorien.any { it.lowercase().contains("sandwich") || it.lowercase().contains("toast") } -> R.drawable.ic_cat_sandwich
                        rezept.kategorien.any { it.lowercase().contains("sauce") } -> R.drawable.ic_cat_saucen
                        rezept.kategorien.any { it.lowercase().contains("suppe") || it.lowercase().contains("eintopf") } -> R.drawable.ic_cat_suppen
                        rezept.kategorien.any { it.lowercase().contains("thermomix") } -> R.drawable.ic_cat_thermomix
                        rezept.kategorien.any { it.lowercase().contains("mocktail") } -> R.drawable.ic_cat_mocktails
                        rezept.kategorien.any { it.lowercase().contains("cocktail") } -> R.drawable.ic_cat_cocktails
                        else -> R.drawable.ic_bc_chef_hat
                    }
                    Icon(
                        painter = painterResource(id = catIcon),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
