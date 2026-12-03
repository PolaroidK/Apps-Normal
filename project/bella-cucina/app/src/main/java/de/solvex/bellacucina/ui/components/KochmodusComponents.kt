package de.solvex.bellacucina.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.solvex.bellacucina.ui.theme.BrandPrimary

import java.util.Locale
import de.solvex.bellacucina.ui.theme.*

@Composable
fun KochmodusTimer(
    sekunden: Long,
    aktiv: Boolean,
    onToggle: () -> Unit,
    onSetTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = BrandPrimary.copy(alpha = 0.1f),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onSetTimer) {
                Icon(Icons.Default.Timer, "Timer einstellen", tint = BrandPrimary)
            }
            
            val mins = sekunden / 60
            val secs = sekunden % 60
            Text(
                text = String.format(Locale.US, "%02d:%02d", mins, secs),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = BrandPrimary,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            FilledIconButton(
                onClick = onToggle,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = BrandPrimary),
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = if (aktiv) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (aktiv) "Timer pausieren" else "Timer fortsetzen",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
fun ZubereitungsSchrittCard(
    index: Int,
    schritt: String,
    modifier: Modifier = Modifier,
    zutatenFuerSchritt: List<String> = emptyList()
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = BrandPrimary,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "SCHRITT ${index + 1}",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(20.dp))
            
            Text(
                text = schritt,
                fontSize = 20.sp,
                lineHeight = 34.sp,
                color = BrandInk,
                fontWeight = FontWeight.Medium
            )

            if (zutatenFuerSchritt.isNotEmpty()) {
                Spacer(modifier = Modifier.height(20.dp))

                Surface(
                    color = BrandPrimary.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Für diesen Schritt",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandPrimary
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        zutatenFuerSchritt.forEach { zutat ->
                            Text(
                                text = "• $zutat",
                                fontSize = 16.sp,
                                lineHeight = 24.sp,
                                color = BrandInk
                            )
                        }
                    }
                }
            }
        }
    }
}
