package de.solvex.store.ui.store

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.solvex.store.domain.model.AppModel
import de.solvex.store.domain.repository.DownloadStatus
import de.solvex.store.domain.repository.TransferStatus
import de.solvex.store.ui.components.*

@Composable
fun AppCard(
    app: AppModel,
    downloadStatus: DownloadStatus,
    isInstalled: Boolean,
    hasUpdate: Boolean,
    hasWatchUpdate: Boolean = false,
    onClick: () -> Unit,
    onInstallClick: (AppModel) -> Unit,
    modifier: Modifier = Modifier,
    watchTransfer: TransferStatus? = null
) {
    var expanded by rememberSaveable(app.id, app.description) { mutableStateOf(false) }
    var descriptionOverflows by remember(app.id, app.description) { mutableStateOf(false) }
    val showsUpdate = hasUpdate || hasWatchUpdate
    val watchActionAvailable = (!isInstalled || hasWatchUpdate) &&
        (watchTransfer == TransferStatus.Idle || watchTransfer is TransferStatus.Error)
    Column(modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.weight(1f).clickable(onClickLabel = "App-Details öffnen", onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                StoreAppIcon(iconUrl = app.iconUrl, contentDescription = null, size = 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(app.appName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (!expanded || showsUpdate) Text(
                        if (hasUpdate || hasWatchUpdate) "${if (hasWatchUpdate && !hasUpdate) "Watch-Update" else "Neue Version"} ${if (hasWatchUpdate && !hasUpdate) app.wearVersion.ifBlank { app.version } else app.version}"
                        else app.description.ifBlank { app.category }.replace('\n', ' '),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        onTextLayout = { if (!showsUpdate) descriptionOverflows = it.hasVisualOverflow }
                    )
                    if (app.areaId.isNotBlank()) Text(app.areaName.ifBlank { "Freigeschalteter Bereich" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            FilledTonalButton(
                onClick = { onInstallClick(app) },
                enabled = if (watchTransfer != null) watchActionAvailable else
                    downloadStatus !is DownloadStatus.Downloading && downloadStatus != DownloadStatus.Installing,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = .45f), contentColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.heightIn(min = 48.dp).widthIn(max = 132.dp)
            ) {
                Text(when {
                    watchTransfer != null -> when {
                        watchTransfer == TransferStatus.Connecting -> "Verbindet …"
                        watchTransfer is TransferStatus.Transferring -> "Sendet …"
                        isInstalled && !hasWatchUpdate -> "Installiert"
                        watchTransfer == TransferStatus.Success -> "Gesendet"
                        watchTransfer is TransferStatus.Error -> "Erneut"
                        hasWatchUpdate -> "Aktualisieren"
                        else -> "Installieren"
                    }
                    downloadStatus is DownloadStatus.Error -> "Erneut"
                    downloadStatus is DownloadStatus.Success -> "Fortsetzen"
                    downloadStatus is DownloadStatus.Downloading -> "Lädt …"
                    downloadStatus == DownloadStatus.Installing -> "Installiert …"
                    hasUpdate || hasWatchUpdate -> "Aktualisieren"
                    isInstalled -> "Öffnen"
                    else -> "Installieren"
                }, style = MaterialTheme.typography.labelMedium)
            }
        }
        if (expanded) Text(app.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (app.description.isNotBlank() && (expanded || descriptionOverflows || showsUpdate)) {
            TextButton(onClick = { expanded = !expanded }, contentPadding = PaddingValues(horizontal = 0.dp), modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (expanded) "Weniger anzeigen" else "Mehr anzeigen")
            }
        }
        when (downloadStatus) {
            is DownloadStatus.Downloading -> DownloadProgressPanel(downloadStatus)
            DownloadStatus.Installing -> InstallProgressPanel()
            is DownloadStatus.Error -> Text(downloadStatus.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            else -> Unit
        }
        when (watchTransfer) {
            is TransferStatus.Transferring -> LinearProgressIndicator(
                progress = { watchTransfer.progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
            is TransferStatus.Error -> Text(watchTransfer.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            else -> Unit
        }
    }
}
