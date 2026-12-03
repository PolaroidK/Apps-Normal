package de.solvex.store.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import de.solvex.store.domain.model.AppModel
import de.solvex.store.domain.model.phoneChangelog
import de.solvex.store.domain.repository.DownloadStatus
import de.solvex.store.domain.repository.TransferStatus
import de.solvex.store.ui.components.DownloadButton
import de.solvex.store.ui.components.DownloadProgressPanel
import de.solvex.store.ui.components.InstallProgressPanel
import de.solvex.store.ui.components.SolvexBackground
import de.solvex.store.ui.components.StoreAppIcon
import de.solvex.store.ui.store.StoreViewModel
import de.solvex.store.ui.theme.SolvexTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AppRatingInput(
    val rating: Int,
    val improvementText: String,
    val displayName: String,
    val email: String
)

@Composable
fun AppDetailScreen(
    app: AppModel,
    downloadStatus: DownloadStatus,
    isInstalled: Boolean,
    hasUpdate: Boolean,
    onBackClick: () -> Unit,
    onInstallClick: (AppModel) -> Unit,
    onWatchInstallClick: (AppModel) -> Unit = {},
    hasWatch: Boolean = false,
    isWatchInstalled: Boolean = false,
    hasWatchUpdate: Boolean = false,
    watchTransferStatus: TransferStatus = TransferStatus.Idle,
    watchStatus: StoreViewModel.WatchStatus = StoreViewModel.WatchStatus.Idle,
    watchDetails: Boolean = false,
    onRateClick: (String, AppRatingInput) -> Unit = { _, _ -> }
) {
    // Index des Screenshots, der bildschirmfüllend gezeigt wird; null heißt zu.
    var enlargedScreenshot by remember { mutableStateOf<Int?>(null) }
    var descriptionExpanded by remember(app.id) { mutableStateOf(false) }
    // Uhr-APKs tragen keinen Changelog; die Uhr-Ansicht zeigt daher keine Änderungen.
    val changelog = remember(app, watchDetails) { if (watchDetails) "" else app.phoneChangelog() }
    var changelogExpanded by remember(changelog) { mutableStateOf(false) }
    var ratingOpen by remember(app.id) { mutableStateOf(false) }
    var descriptionOverflows by remember(app.id) { mutableStateOf(false) }
    var changelogOverflows by remember(changelog) { mutableStateOf(false) }
    val version = if (watchDetails) app.wearVersion.ifBlank { app.version } else app.version
    val versionCode = if (watchDetails && app.wearVersionCode > 0) app.wearVersionCode else app.versionCode

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { CompactDetailHeader(onBackClick = onBackClick) },
        bottomBar = {
            if (!watchDetails && app.apkUrl.isNotBlank()) Surface(color = MaterialTheme.colorScheme.surface) {
                DownloadButton(status = downloadStatus, isInstalled = isInstalled, hasUpdate = hasUpdate,
                    onClick = { onInstallClick(app) }, modifier = Modifier.fillMaxWidth().padding(16.dp))
            }
        }
    ) { padding ->
    Box(modifier = Modifier.fillMaxSize().padding(padding)) {

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 6.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
                AppHero(
                    app = app,
                    isInstalled = isInstalled,
                    hasUpdate = hasUpdate,
                    version = version
                )

                if (watchDetails) {
                    WatchInstallArea(
                        app = app,
                        hasWatch = hasWatch,
                        isWatchInstalled = isWatchInstalled,
                        hasWatchUpdate = hasWatchUpdate,
                        watchTransferStatus = watchTransferStatus,
                        watchStatus = watchStatus,
                        onWatchInstallClick = onWatchInstallClick
                    )
                }

                when (downloadStatus) {
                    is DownloadStatus.Downloading -> DownloadProgressPanel(status = downloadStatus)
                    DownloadStatus.Installing -> InstallProgressPanel()
                    else -> Unit
                }

                if (app.screenshots.isNotEmpty()) {
                    DetailBlock(title = "Screenshots", framed = false) {
                        LazyRow(
                            contentPadding = PaddingValues(vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.height(248.dp)
                        ) {
                            itemsIndexed(app.screenshots) { index, screenshotUrl ->
                                AsyncImage(
                                    model = screenshotUrl,
                                    contentDescription = "Screenshot ${index + 1} vergrößern",
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .width(146.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { enlargedScreenshot = index },
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }
                }

                DetailBlock(title = "Beschreibung") {
                    Text(
                        text = app.description.ifBlank { "Keine Beschreibung vorhanden." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = if (descriptionExpanded) Int.MAX_VALUE else 4,
                        onTextLayout = { if (!descriptionExpanded) descriptionOverflows = it.hasVisualOverflow },
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = MaterialTheme.typography.bodyMedium.lineHeight
                    )
                }

                if (descriptionExpanded || descriptionOverflows) TextButton(onClick = { descriptionExpanded = !descriptionExpanded }) { Text(if (descriptionExpanded) "Weniger anzeigen" else "Mehr zur App") }

                if (changelog.isNotBlank()) {
                    DetailBlock(title = "Was ist neu") {
                        Text(
                            text = changelog,
                            maxLines = if (changelogExpanded) Int.MAX_VALUE else 5,
                            onTextLayout = { if (!changelogExpanded) changelogOverflows = it.hasVisualOverflow },
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (changelogExpanded || changelogOverflows) TextButton(onClick = { changelogExpanded = !changelogExpanded }) { Text(if (changelogExpanded) "Weniger Änderungen" else "Alle Änderungen") }
                Text("${app.ratingCount} Bewertungen", style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { ratingOpen = true }) { Text("Bewertung schreiben") }

                DetailBlock(title = "Informationen") {
                    InfoRow(label = "Entwickler", value = app.publisherName.ifBlank { "Solvex" })
                    InfoDivider()
                    InfoRow(label = "Aktualisiert", value = formatDate(app.releaseDate))
                    InfoDivider()
                    InfoRow(label = "Version", value = version.ifBlank { "Unbekannt" })
                    InfoDivider()
                    InfoRow(label = "Build", value = "v$versionCode")
                    if (app.supportedDevices.isNotEmpty()) {
                        InfoDivider()
                        InfoRow(label = "Geräte", value = app.supportedDevices.joinToString(", "))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
        }

        if (ratingOpen) Dialog(onDismissRequest = { ratingOpen = false }) {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                    TextButton(onClick = { ratingOpen = false }) { Text("Schließen") }
                    RatingSection(app.averageRating, app.ratingCount) { onRateClick(app.id, it) }
                }
            }
        }
        enlargedScreenshot?.let { index ->
            ScreenshotViewer(
                screenshots = app.screenshots,
                startIndex = index,
                onClose = { enlargedScreenshot = null }
            )
        }
    }
    }
}

/**
 * Zeigt einen Screenshot bildschirmfüllend.
 *
 * Die Reihe auf der Detailseite ist beschnitten und knapp 150 dp breit; darauf
 * ist von der Oberfläche einer App nichts zu erkennen. Ein Tippen öffnet
 * deshalb diese Ansicht: wischen zwischen den Bildern, ziehen zum Vergrößern,
 * Doppeltippen als Abkürzung.
 */
// `canPan` ist als Foundation-API noch als experimentell gekennzeichnet. Ohne sie
// verschluckt der Zoom-Griff jede Wischgeste und das Blättern wäre unmöglich.
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ScreenshotViewer(
    screenshots: List<String>,
    startIndex: Int,
    onClose: () -> Unit
) {
    if (screenshots.isEmpty()) return

    Dialog(
        onDismissRequest = onClose,
        // Ohne dies bliebe der Dialog in der Breite eines Standarddialogs
        // stecken, und genau die Größe ist hier der Zweck.
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val pagerState = rememberPagerState(
            initialPage = startIndex.coerceIn(0, screenshots.lastIndex)
        ) { screenshots.size }

        // Vergrößerung und Verschiebung liegen bewusst hier und nicht je Seite:
        // Nur so lässt sich das Wischen abschalten, solange ein Bild vergrößert
        // ist - sonst kämpften Ziehen und Blättern um dieselbe Geste.
        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }

        val zoomState = rememberTransformableState { zoomChange, panChange, _ ->
            scale = (scale * zoomChange).coerceIn(1f, 4f)
            // Bei Normalgröße auch die Verschiebung zurücksetzen, sonst bliebe
            // das Bild neben dem Sichtfeld hängen.
            offset = if (scale <= 1f) Offset.Zero else offset + panChange
        }

        LaunchedEffect(pagerState.currentPage) {
            scale = 1f
            offset = Offset.Zero
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                // Undurchsichtig: Bei einem angedeuteten Schleier schimmerte die
                // Detailseite durch das Bild und machte es unlesbar.
                .background(Color.Black)
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = scale <= 1f,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        // `transformable` mit `canPan` statt detectTransformGestures:
                        // Letzteres verbraucht jede Zieh-Geste, sobald sie den
                        // Schwellwert überschreitet - auch bei Normalgröße. Der
                        // Pager bekam den Wisch dadurch nie zu sehen, und man
                        // musste das Bild schließen, um das nächste zu öffnen.
                        // `canPan` lehnt das Ziehen bei Normalgröße ab, sodass
                        // der Wisch durchgereicht wird; Zoomen bleibt möglich.
                        .transformable(
                            state = zoomState,
                            canPan = { scale > 1f }
                        )
                        .pointerInput(page) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.5f
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = screenshots[page],
                        contentDescription = "Screenshot ${page + 1} von ${screenshots.size}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp)
                            .padding(top = 72.dp, bottom = 32.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            }
                    )
                }
            }

            // Zähler und Schließen stehen zusammen oben. Am unteren Rand lag der
            // Zähler außerhalb des sichtbaren Bereichs des Dialogfensters -
            // vorhanden im Baum, aber nicht zu sehen.
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (screenshots.size > 1) {
                        "${pagerState.currentPage + 1} / ${screenshots.size}"
                    } else {
                        ""
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.82f)
                )
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Schließen",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactDetailHeader(onBackClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBackClick,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Zurück",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text("App-Details", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppHero(
    app: AppModel,
    isInstalled: Boolean,
    hasUpdate: Boolean,
    version: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                StoreAppIcon(
                    iconUrl = app.iconUrl,
                    contentDescription = null,
                    size = 74.dp
                )
                if (hasUpdate) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 6.dp, y = (-6).dp),
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Text(
                            text = "Update",
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "von ${app.publisherName.ifBlank { "Solvex" }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetaPill(app.category, emphasized = true)
            MetaPill("Version $version")
            MetaPill(if (isInstalled) "Installiert" else app.releaseChannel)
            if (app.ratingCount > 0) {
                MetaPill(String.format(Locale.GERMANY, "%.1f ★", app.averageRating))
            }
        }


        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
    }
}

@Composable
private fun WatchInstallArea(
    app: AppModel,
    hasWatch: Boolean,
    isWatchInstalled: Boolean,
    hasWatchUpdate: Boolean,
    watchTransferStatus: TransferStatus,
    watchStatus: StoreViewModel.WatchStatus,
    onWatchInstallClick: (AppModel) -> Unit
) {
    if (!hasWatch || !app.offersWatchInstallation) return

    val canSendToWatch = !isWatchInstalled || hasWatchUpdate
    val canStartTransfer = canSendToWatch &&
        (watchTransferStatus == TransferStatus.Idle || watchTransferStatus is TransferStatus.Error)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { onWatchInstallClick(app) },
                modifier = Modifier.weight(1f),
                enabled = canStartTransfer,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                when (watchTransferStatus) {
                    TransferStatus.Idle -> {
                        Icon(Icons.Rounded.Watch, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            when {
                                hasWatchUpdate -> "Watch updaten"
                                isWatchInstalled -> "Auf Watch installiert"
                                else -> "Auf Watch laden"
                            }
                        )
                    }
                    TransferStatus.Connecting -> {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Suche...")
                    }
                    is TransferStatus.Transferring -> {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(watchTransferStatus.message, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TransferStatus.Success -> {
                        Icon(Icons.Rounded.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Gesendet")
                    }
                    is TransferStatus.Error -> {
                        Icon(Icons.Rounded.Error, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Erneut versuchen")
                    }
                }
            }

            FilledTonalButton(
                onClick = {},
                modifier = Modifier.width(108.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = when (watchStatus) {
                        StoreViewModel.WatchStatus.Ready -> de.solvex.store.ui.theme.SolveXGreen.copy(alpha = 0.15f)
                        StoreViewModel.WatchStatus.Offline -> MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                        StoreViewModel.WatchStatus.Checking -> de.solvex.store.ui.theme.SolveXWarning.copy(alpha = 0.15f)
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    contentColor = when (watchStatus) {
                        StoreViewModel.WatchStatus.Ready -> de.solvex.store.ui.theme.SolveXGreen
                        StoreViewModel.WatchStatus.Offline -> MaterialTheme.colorScheme.error
                        StoreViewModel.WatchStatus.Checking -> de.solvex.store.ui.theme.SolveXWarning
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when (watchStatus) {
                                    StoreViewModel.WatchStatus.Ready -> de.solvex.store.ui.theme.SolveXGreen
                                    StoreViewModel.WatchStatus.Offline -> MaterialTheme.colorScheme.error
                                    StoreViewModel.WatchStatus.Checking -> de.solvex.store.ui.theme.SolveXWarning
                                    else -> Color.Gray
                                }
                            )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when (watchStatus) {
                            StoreViewModel.WatchStatus.Ready -> "Bereit"
                            StoreViewModel.WatchStatus.Offline -> "Offline"
                            StoreViewModel.WatchStatus.Checking -> "Suche"
                            else -> "Status"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (watchTransferStatus is TransferStatus.Transferring) {
            LinearProgressIndicator(
                progress = { watchTransferStatus.progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (watchTransferStatus is TransferStatus.Error) {
            Text(watchTransferStatus.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun MetaPill(text: String, emphasized: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (emphasized) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f)
        },
        contentColor = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RatingSection(
    averageRating: Double,
    ratingCount: Int,
    onSubmit: (AppRatingInput) -> Unit
) {
    var selectedRating by remember { mutableIntStateOf(0) }
    var improvementText by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }

    DetailBlock(title = "Bewertung abgeben", framed = false) {
        Text("Feedback und freiwillige Angaben sind für Nutzer mit Zugriff auf diese App und Administratoren abrufbar.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column {
                Text(
                    text = if (ratingCount > 0) {
                        String.format(Locale.GERMANY, "%.1f von 5", averageRating)
                    } else {
                        "Noch keine Bewertung"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = if (ratingCount == 1) "1 Bewertung" else "$ratingCount Bewertungen",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(5) { index ->
                    val rating = index + 1
                    IconButton(
                        onClick = {
                            selectedRating = rating
                            submitted = false
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (rating <= selectedRating) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = "$rating Sterne",
                            tint = if (rating <= selectedRating) de.solvex.store.ui.theme.SolveXWarning else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = improvementText,
            onValueChange = {
                improvementText = it.take(1200)
                submitted = false
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Verbesserungsvorschlag") },
            placeholder = { Text("Was sollte verbessert werden?") },
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(8.dp)
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = displayName,
                onValueChange = {
                    displayName = it.take(80)
                    submitted = false
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Name") },
                singleLine = true,
                shape = RoundedCornerShape(8.dp)
            )
            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it.take(160)
                    submitted = false
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("E-Mail optional") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(8.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (selectedRating == 0) "Bitte zuerst Sterne auswählen." else "Dein Feedback hilft bei Verbesserungen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    if (selectedRating == 0) return@Button
                    onSubmit(
                        AppRatingInput(
                            rating = selectedRating,
                            improvementText = improvementText,
                            displayName = displayName,
                            email = email
                        )
                    )
                    submitted = true
                },
                enabled = selectedRating > 0,
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (submitted) "Gesendet" else "Absenden")
            }
        }
    }
}

@Composable
private fun DetailBlock(
    title: String,
    framed: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (framed) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                tonalElevation = 0.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(min = 92.dp, max = 124.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun InfoDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f))
}

private fun formatDate(timestamp: Long): String {
    if (timestamp == 0L) return "Unbekannt"
    val sdf = SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY)
    return sdf.format(Date(timestamp))
}

@Preview(showBackground = true)
@Composable
fun AppDetailScreenPreview() {
    SolvexTheme {
        AppDetailScreen(
            app = AppModel(
                appName = "Solvex Store",
                packageName = "de.solvex.store",
                version = "1.0.0",
                description = "Dies ist eine ausführliche Beschreibung der Solvex Plattform.",
                changelog = "Frisches Layout und kleinere Verbesserungen.",
                releaseDate = System.currentTimeMillis(),
                versionCode = 1,
                releaseChannel = "Stabil",
                category = "System",
                screenshots = listOf("", "", ""),
                supportedDevices = listOf("Smartphone", "Tablet"),
                averageRating = 4.4,
                ratingCount = 8
            ),
            downloadStatus = DownloadStatus.Idle,
            isInstalled = true,
            hasUpdate = false,
            onBackClick = {},
            onInstallClick = {}
        )
    }
}
