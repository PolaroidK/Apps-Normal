package de.solvex.plansync.ui.screens.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SyncDisabled
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.solvex.plansync.R
import de.solvex.plansync.ui.viewmodel.SyncConnectionState

@Composable
fun WorkTimeMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun SyncStatusBanner(syncConnectionState: SyncConnectionState, syncGroupId: String?, partnerName: String) {
    val (icon, text, color) = when {
        syncConnectionState == SyncConnectionState.ERROR -> Triple(Icons.Default.SyncProblem, "Synchronisierung fehlgeschlagen. Verbindung prüfen.", MaterialTheme.colorScheme.error)
        syncGroupId == null -> Triple(Icons.Default.Info, "Nicht verbunden", MaterialTheme.colorScheme.onSurfaceVariant)
        syncConnectionState == SyncConnectionState.LIVE -> Triple(Icons.Default.Sync, "Synchron mit $partnerName", de.solvex.plansync.ui.theme.readableShiftColor(Color(0xFF4CAF50), MaterialTheme.colorScheme.surface))
        syncConnectionState == SyncConnectionState.CONNECTING -> Triple(Icons.Default.Sync, "Verbinde...", MaterialTheme.colorScheme.primary)
        else -> Triple(Icons.Default.SyncDisabled, "Lokal (Offline)", MaterialTheme.colorScheme.secondary)
    }

    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold)
        }
    }
}

fun planSyncHeaderLogoForTheme(themeName: String): Int = when (themeName) {
    "cyan" -> R.drawable.plansync_header_logo_puderblau
    "orange" -> R.drawable.plansync_header_logo_pfirsich
    "slate" -> R.drawable.plansync_header_logo_nebelblau
    "onyx" -> R.drawable.plansync_header_logo_neutral
    "darkGreen" -> R.drawable.plansync_header_logo_salbei
    "anthracite" -> R.drawable.plansync_header_logo_mauve
    "taupe" -> R.drawable.plansync_header_logo_warm_taupe
    else -> R.drawable.plansync_header_logo_pfirsich
}

fun planSyncLogoForTheme(themeName: String): Int = when (themeName) {
    "cyan" -> R.drawable.plansync_logo_puderblau
    "orange" -> R.drawable.plansync_logo_pfirsich
    "slate" -> R.drawable.plansync_logo_nebelblau
    "onyx" -> R.drawable.plansync_logo_neutral
    "darkGreen" -> R.drawable.plansync_logo_salbei
    "anthracite" -> R.drawable.plansync_logo_mauve
    "taupe" -> R.drawable.plansync_logo_warm_taupe
    else -> R.drawable.plansync_logo_pfirsich
}
