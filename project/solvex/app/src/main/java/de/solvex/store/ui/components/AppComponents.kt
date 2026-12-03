package de.solvex.store.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import de.solvex.store.R
import de.solvex.store.domain.repository.DownloadStatus
import java.util.*

@Composable
fun StoreAppIcon(
    iconUrl: String,
    contentDescription: String?,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val iconSizePx = with(LocalDensity.current) { size.roundToPx() }
    val fallbackPainter = painterResource(R.drawable.solvex_launcher_padded)

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.12f))
    ) {
        AsyncImage(
            model = storeIconRequest(context, iconUrl, iconSizePx),
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize(),
            placeholder = fallbackPainter,
            error = fallbackPainter,
            fallback = fallbackPainter,
            contentScale = ContentScale.Fit,
            filterQuality = FilterQuality.High
        )
    }
}

@Composable
fun DownloadProgressPanel(status: DownloadStatus.Downloading, modifier: Modifier = Modifier) {
    val animatedProgress by animateFloatAsState(
        targetValue = status.progress,
        label = "Download Progress"
    )
    val percent = (animatedProgress * 100).toInt().coerceIn(0, 100)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Lade APK herunter",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$percent %",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.74f)
            )
            Text(
                text = "${formatBytes(status.bytesPerSecond)}/s",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun InstallProgressPanel(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LinearProgressIndicator(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.74f)
            )
            Text(
                text = "Installation...",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun DownloadButton(
    status: DownloadStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isInstalled: Boolean = false,
    hasUpdate: Boolean = false,
    installedLabel: String = "Öffnen",
    installLabel: String = "Installieren",
    updateLabel: String = "Aktualisieren"
) {
    when (status) {
        is DownloadStatus.Idle, is DownloadStatus.Error -> {
            val icon = if (status is DownloadStatus.Error) Icons.Rounded.Error 
                      else if (hasUpdate) Icons.Rounded.Update 
                      else if (isInstalled) Icons.AutoMirrored.Rounded.OpenInNew
                      else Icons.Rounded.Download
            
            val containerColor = if (status is DownloadStatus.Error) MaterialTheme.colorScheme.error 
                                else MaterialTheme.colorScheme.primary

            FilledTonalButton(
                onClick = onClick,
                modifier = modifier.heightIn(min = 44.dp),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = containerColor,
                    contentColor = if (status is DownloadStatus.Error) {
                        MaterialTheme.colorScheme.onError
                    } else {
                        MaterialTheme.colorScheme.onPrimary
                    }
                )
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        status is DownloadStatus.Error -> "Erneut"
                        hasUpdate -> updateLabel
                        isInstalled -> installedLabel
                        else -> installLabel
                    }
                )
            }
        }
        is DownloadStatus.Downloading, DownloadStatus.Installing -> {
            Box(contentAlignment = Alignment.Center, modifier = modifier.size(48.dp)) {
                if (status is DownloadStatus.Downloading) {
                    CircularProgressIndicator(
                        progress = { status.progress },
                        modifier = Modifier.size(32.dp),
                        strokeWidth = 3.dp
                    )
                } else {
                    CircularProgressIndicator(
                        modifier = Modifier.size(32.dp),
                        strokeWidth = 3.dp
                    )
                }
            }
        }
        is DownloadStatus.Success -> {
            IconButton(
                onClick = onClick,
                modifier = modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Installieren",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    if (kb < 1024) return "${kb.toInt()} KB"
    return String.format(Locale.ROOT, "%.1f MB", kb / 1024.0)
}

@Composable
fun SolvexBackground(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    )
}
