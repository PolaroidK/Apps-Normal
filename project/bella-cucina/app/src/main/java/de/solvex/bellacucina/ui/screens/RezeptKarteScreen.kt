package de.solvex.bellacucina.ui.screens

import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import de.solvex.bellacucina.data.Rezept
import de.solvex.bellacucina.ui.components.*
import de.solvex.bellacucina.ui.theme.*
import de.solvex.bellacucina.ui.viewmodels.RecipeDetailViewModel
import kotlinx.coroutines.launch

@Composable
fun RezeptKarteScreen(
    rezept: Rezept,
    onKorbiZutaten: (Rezept, List<String>) -> Unit,
    favoritenStand: Int = 0,
    viewModel: RecipeDetailViewModel,
    überschrift: String? = null,
    onSwipeLinks: () -> Unit,
    onSwipeRechts: () -> Unit,
    onKochmodusStarten: (Rezept) -> Unit
) {
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val angepasst = viewModel.angepasstesRezept
    LaunchedEffect(rezept) { viewModel.aktualisiereRezept(rezept) }
    LaunchedEffect(rezept.id) { offsetX.snapTo(0f) }
    LaunchedEffect(favoritenStand) { viewModel.aktualisiereFavorit() }

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!überschrift.isNullOrBlank()) {
            Text(
                text = überschrift, fontSize = 24.sp, fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.Medium, color = BrandPrimary,
                modifier = Modifier.padding(bottom = 16.dp, top = 12.dp)
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth()
                .graphicsLayer {
                    val currentX = offsetX.value
                    val progress = (kotlin.math.abs(currentX) / 800f).coerceAtMost(1f)
                    translationX = currentX
                    rotationZ = currentX / 45f
                    scaleX = 1f - (progress * 0.1f)
                    scaleY = 1f - (progress * 0.1f)
                    alpha = 1f - (progress * 0.5f)
                }
                .pointerInput(rezept.id) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, drag -> scope.launch { offsetX.snapTo(offsetX.value + drag) } },
                        onDragEnd = {
                            scope.launch {
                                if (offsetX.value > 280f) {
                                    offsetX.animateTo(1000f, tween(150))
                                    onSwipeRechts()
                                } else if (offsetX.value < -280f) {
                                    offsetX.animateTo(-1000f, tween(150))
                                    onSwipeLinks()
                                } else {
                                    offsetX.animateTo(0f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMedium))
                                }
                            }
                        }
                    )
                }
                .padding(horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            RecipeImageCard(rezept)
            Spacer(modifier = Modifier.height(28.dp))
            RecipeTitle(rezept.name)
            Spacer(modifier = Modifier.height(12.dp))
            RecipeInfoGrid(angepasst)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                IconButton(onClick = { viewModel.aenderePortionen(-1) }, enabled = viewModel.portionen > 1) {
                    Icon(Icons.Default.Remove, contentDescription = "Portionszahl verringern", tint = BrandPrimary)
                }
                Text("${angepasst.portionen} ${de.solvex.bellacucina.data.mengenart(rezept.kategorien).wort(angepasst.portionen)}",
                    color = BrandInk, fontWeight = FontWeight.Bold)
                IconButton(onClick = { viewModel.aenderePortionen(1) }, enabled = viewModel.portionen < 9999) {
                    Icon(Icons.Default.Add, contentDescription = "Portionszahl erhöhen", tint = BrandPrimary)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            RecipeActions(
                favorit = viewModel.isFavorite,
                onKochmodus = { onKochmodusStarten(angepasst) },
                onToggleFavorit = { viewModel.toggleFavorite() }
            )
            viewModel.fehler?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider(color = BrandAccent.copy(alpha = 0.22f))
            Spacer(modifier = Modifier.height(24.dp))

            if (!rezept.tipps.isNullOrBlank()) {
                RecipeTip(rezept.tipps)
                Spacer(modifier = Modifier.height(24.dp))
                HorizontalDivider(color = BrandAccent.copy(alpha = 0.22f))
                Spacer(modifier = Modifier.height(18.dp))
            }

            RecipeZutatenList(
                zutaten = angepasst.zutaten,
                onKorbiZutaten = { onKorbiZutaten(angepasst, it) }
            )

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = BrandAccent.copy(alpha = 0.22f))
            Spacer(modifier = Modifier.height(18.dp))

            RecipePreparationSteps(rezept.zubereitung)

            Spacer(modifier = Modifier.height(50.dp))
            HorizontalDivider(color = BrandAccent.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(24.dp))

            RecipeFeedbackSection(rezept, viewModel.comment, onCommentChange = { viewModel.comment = it })
        }
        Spacer(modifier = Modifier.height(40.dp))
    }
}

@Composable
fun RecipeFeedbackSection(rezept: Rezept, comment: String, onCommentChange: (String) -> Unit) {
    val context = LocalContext.current
    Text("Persönliche Notiz / Feedback", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BrandInk)
    Spacer(modifier = Modifier.height(12.dp))
    OutlinedTextField(
        value = comment, onValueChange = onCommentChange, modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Hier kannst du Notizen machen oder Fehler melden...") },
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White)
    )
    Spacer(modifier = Modifier.height(12.dp))
    TextButton(
        onClick = {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = "mailto:solvex@mail.de".toUri()
                putExtra(Intent.EXTRA_SUBJECT, "Feedback/Notiz zu Rezept: ${rezept.name}")
                putExtra(Intent.EXTRA_TEXT, "Rezept: ${rezept.name} (ID: ${rezept.id})\n\n$comment")
            }
            try { context.startActivity(Intent.createChooser(intent, "E-Mail senden...")) } catch (_: Exception) {}
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.AutoMirrored.Filled.Send, null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("An Entwickler senden")
    }
}
