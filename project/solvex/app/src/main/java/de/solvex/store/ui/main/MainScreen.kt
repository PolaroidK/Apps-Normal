package de.solvex.store.ui.main

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.solvex.store.R
import de.solvex.store.ui.navigation.MainDestination
import de.solvex.store.ui.navigation.topLevelDestination
import de.solvex.store.ui.store.StoreViewModel

@Composable
fun MainScreen(
    currentDestination: MainDestination,
    isAdmin: Boolean,
    onNavigate: (MainDestination) -> Unit,
    hasWatch: Boolean = false,
    content: @Composable () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                val items = buildList {
                    add(Triple(MainDestination.Store, Icons.Rounded.Explore, "Entdecken"))
                    add(Triple(MainDestination.Installed, Icons.Rounded.Apps, "Meine Apps"))
                    if (hasWatch) add(Triple(MainDestination.WatchApps, Icons.Rounded.Watch, "Uhr-Apps"))
                    add(Triple(MainDestination.Updates, Icons.Rounded.Update, "Updates"))
                    add(Triple(MainDestination.Settings, Icons.Rounded.Settings, "Einstellungen"))
                }
                items.forEach { (destination, icon, label) ->
                    NavigationBarItem(
                        selected = currentDestination.topLevelDestination() == destination,
                        onClick = { onNavigate(destination) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = .5f), selectedIconColor = MaterialTheme.colorScheme.primary, selectedTextColor = MaterialTheme.colorScheme.primary),
                        icon = { Icon(icon, contentDescription = null) },
                        label = {
                            if (hasWatch) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Text(label)
                            }
                        }
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) { content() }
    }
}

@Composable
fun AppShellHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    greetingName: String? = null,
    hasWatch: Boolean = false,
    watchStatus: StoreViewModel.WatchStatus = StoreViewModel.WatchStatus.Idle
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.solvex_launcher_padded),
                contentDescription = "Solvex App-Icon",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(52.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Solvex", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text(
                    greetingName?.let { "Hallo, $it" } ?: "Dein Appstore",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (title.isNotBlank() || subtitle.isNotBlank() || hasWatch) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (title.isNotBlank()) Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (hasWatch) {
                val statusText = when (watchStatus) {
                    StoreViewModel.WatchStatus.Ready -> "Watch verbunden"
                    StoreViewModel.WatchStatus.Offline -> "Watch offline"
                    StoreViewModel.WatchStatus.Checking -> "Watch wird gesucht …"
                    StoreViewModel.WatchStatus.Idle -> "Watch-Status noch unbekannt"
                }
                val statusColor = when (watchStatus) {
                    StoreViewModel.WatchStatus.Ready -> de.solvex.store.ui.theme.SolveXGreen
                    StoreViewModel.WatchStatus.Offline -> MaterialTheme.colorScheme.error
                    StoreViewModel.WatchStatus.Checking -> de.solvex.store.ui.theme.SolveXWarning
                    StoreViewModel.WatchStatus.Idle -> MaterialTheme.colorScheme.outline
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        contentDescription = "Watch-Verbindungsstatus"
                    }
                ) {
                    Box(Modifier.size(10.dp).background(statusColor, CircleShape))
                    Text(statusText, style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

fun MainDestination.shellTitle(): String = when (this) {
    MainDestination.Store -> "Entdecken"
    MainDestination.WatchApps -> "Uhr-Apps"
    MainDestination.Updates -> "Updates"
    MainDestination.Installed -> "Meine Apps"
    MainDestination.Settings -> "Einstellungen"
    MainDestination.Admin -> "Administration"
    is MainDestination.AppDetail -> "App"
}

fun MainDestination.shellSubtitle(): String = when (this) {
    MainDestination.Store -> "Finde deine nächste App."
    MainDestination.WatchApps -> "Apps für deine Wear-OS-Uhr."
    MainDestination.Updates -> "Immer die neueste vollständige App-Version."
    MainDestination.Installed -> "Deine installierten Solvex-Apps."
    MainDestination.Settings -> "App, Benutzerkonto und Informationen."
    MainDestination.Admin -> "Konten anlegen und Rollen vergeben."
    is MainDestination.AppDetail -> ""
}
