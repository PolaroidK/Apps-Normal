package de.solvex.store.ui.store

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.solvex.store.domain.model.AppModel
import de.solvex.store.domain.repository.DownloadStatus
import de.solvex.store.domain.repository.TransferStatus
import de.solvex.store.ui.main.AppShellHeader
import de.solvex.store.ui.main.shellTitle
import de.solvex.store.ui.main.shellSubtitle
import de.solvex.store.ui.navigation.MainDestination
import de.solvex.store.ui.navigation.usesWatchAction

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun StoreScreen(
    destination: MainDestination,
    uiState: StoreViewModel.StoreUiState,
    downloadStatuses: Map<String, DownloadStatus>,
    isRefreshing: Boolean,
    hasWatch: Boolean = false,
    watchStatus: StoreViewModel.WatchStatus = StoreViewModel.WatchStatus.Idle,
    greetingName: String? = null,
    onRefresh: () -> Unit,
    onAppClick: (AppModel) -> Unit,
    onInstallClick: (AppModel) -> Unit,
    onUpdateAllClick: () -> Unit = {},
    watchTransfers: Map<String, TransferStatus> = emptyMap()
) {
    // Eine Suche gilt nur für den aktuellen Besuch, nicht für spätere Rückkehr.
    var query by remember(destination) { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    val apps = (uiState as? StoreViewModel.StoreUiState.Success)?.apps.orEmpty()
        .filter { hasWatch || !it.isWatchOnlyApp }
    val categories = apps.map { it.app.category }.filter { it.isNotBlank() }.distinct().sorted()
    val selectedCategory = category.takeIf { it in categories }.orEmpty()
    fun showsUpdate(entry: StoreViewModel.AppWithUpdateStatus): Boolean =
        if (entry.usesWatchAction(destination, hasWatch)) entry.hasWatchUpdate else entry.hasUpdate
    val visible = apps.filter {
        destination == MainDestination.Updates || ((selectedCategory.isEmpty() || it.app.category == selectedCategory) &&
            (it.app.appName.contains(query.trim(), ignoreCase = true) ||
                it.app.description.contains(query.trim(), ignoreCase = true)))
    }.sortedWith(compareByDescending<StoreViewModel.AppWithUpdateStatus>(::showsUpdate).thenBy { it.app.appName.lowercase() })
    val updateCount = visible.count(::showsUpdate)
    val listState = rememberLazyListState()
    PullToRefreshBox(isRefreshing = isRefreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().testTag("app-list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "header") {
                AppShellHeader(
                    if (destination == MainDestination.Updates) "" else destination.shellTitle(),
                    if (destination == MainDestination.Updates) "" else destination.shellSubtitle(),
                    greetingName = greetingName,
                    hasWatch = hasWatch, watchStatus = watchStatus
                )
            }
            if (destination != MainDestination.Updates) {
                stickyHeader(key = "filters") {
                    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(bottom = 8.dp)) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            label = { Text("Apps suchen") },
                            leadingIcon = { Icon(Icons.Rounded.Search, null) },
                            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Suche löschen") } },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        )
                        if (categories.size > 1) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item { FilterChip(selected = selectedCategory.isEmpty(), onClick = { category = "" }, label = { Text("Alle") }) }
                                items(categories) { value -> FilterChip(selected = selectedCategory == value, onClick = { category = value }, label = { Text(value) }) }
                            }
                        }
                    }
                }
            } else {
                stickyHeader(key = "updates-title") {
                    Text(
                        "Updates",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
                            .padding(vertical = 12.dp).testTag("updates-heading")
                    )
                }
                item(key = "updates-description") {
                    Text(destination.shellSubtitle(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (destination == MainDestination.Updates && updateCount > 0) item(key = "updateAll") {
                Text("$updateCount ${if (updateCount == 1) "Update verfügbar" else "Updates verfügbar"}", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
                Button(onClick = onUpdateAllClick, modifier = Modifier.fillMaxWidth()) { Text("Alle aktualisieren") }
            }
            when {
                uiState is StoreViewModel.StoreUiState.Loading -> item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                uiState is StoreViewModel.StoreUiState.Error -> item { EmptyState(uiState.message, true) }
                visible.isEmpty() -> item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 36.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (destination == MainDestination.Updates) Icon(Icons.Rounded.CheckCircleOutline, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(when {
                            query.isNotBlank() || selectedCategory.isNotBlank() -> "Keine passenden Apps gefunden."
                            destination == MainDestination.Updates -> "Alles auf dem neuesten Stand"
                            destination == MainDestination.Installed -> "Noch keine Apps installiert."
                            destination == MainDestination.WatchApps -> "Aktuell sind keine Uhr-Apps verfügbar."
                            else -> "Aktuell sind keine Apps verfügbar."
                        }, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            items(visible, key = { it.app.id.ifBlank { it.app.packageName } }) { entry ->
                val watchAction = entry.usesWatchAction(destination, hasWatch)
                AppCard(
                    app = entry.app,
                    downloadStatus = if (watchAction) DownloadStatus.Idle else downloadStatuses[entry.app.packageName] ?: DownloadStatus.Idle,
                    isInstalled = if (watchAction) entry.isWatchInstalled else entry.isInstalled,
                    hasUpdate = !watchAction && entry.hasUpdate,
                    hasWatchUpdate = watchAction && entry.hasWatchUpdate,
                    watchTransfer = if (watchAction) watchTransfers[entry.app.packageName] ?: TransferStatus.Idle else null,
                    onClick = { onAppClick(entry.app) },
                    onInstallClick = onInstallClick
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
            }
        }
    }
}

@Composable
fun EmptyState(message: String, isError: Boolean = false) {
    Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isError) Text("Daten konnten nicht geladen werden", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium)
        Text(message)
    }
}
