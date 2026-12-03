package de.solvex.plansync.ui.screens.main

import de.solvex.plansync.ui.components.CurrentCompanyLogo
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.solvex.plansync.ui.screens.MainSubScreen

@Composable
fun MainTopBar(theme: String, sub: MainSubScreen, onLogout: () -> Unit, onBack: () -> Unit, onSettings: () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth().statusBarsPadding(), color = colors.background) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val settings = sub == MainSubScreen.SETTINGS
            val separateLogout = settings && maxWidth < 400.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale
            val sideSpace = if (settings && !separateLogout) 100.dp else 56.dp
            Column {
                Box(Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = sideSpace, vertical = 12.dp)
                        .align(Alignment.Center), contentAlignment = Alignment.Center) {
                        if (settings) Text("Einstellungen", Modifier.testTag("app-header-title"),
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        else Row(Modifier.testTag("app-header-title"), horizontalArrangement = Arrangement.Center) {
                            Text("Plan", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("Sync", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.primary)
                        }
                    }
                    if (settings) IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück zum Plan")
                    }
                    if (!settings) IconButton(onClick = onSettings, modifier = Modifier.align(Alignment.CenterEnd)) {
                        Icon(Icons.Default.Settings, "Einstellungen", tint = colors.onSurfaceVariant)
                    }
                    else if (!separateLogout) TextButton(onClick = onLogout, modifier = Modifier.align(Alignment.CenterEnd),
                        colors = ButtonDefaults.textButtonColors(contentColor = de.solvex.plansync.ui.theme.readableShiftColor(colors.primary, colors.background))) { Text("Abmelden") }
                }
                if (!settings) CurrentCompanyLogo(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp))
                if (separateLogout) TextButton(onClick = onLogout, modifier = Modifier.align(Alignment.End),
                    colors = ButtonDefaults.textButtonColors(contentColor = de.solvex.plansync.ui.theme.readableShiftColor(colors.primary, colors.background))) { Text("Abmelden") }
            }
        }
    }
}

@Composable
fun MainBottomBar(sub: MainSubScreen, onSubScreenChange: (MainSubScreen) -> Unit, onTodayClick: () -> Unit, shared: Boolean = false, onShared: () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    val accent = de.solvex.plansync.ui.theme.readableShiftColor(colors.primary, colors.surface)
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        color = colors.surface, shadowElevation = 2.dp) {
        NavigationBar(containerColor = colors.surface, tonalElevation = 0.dp) {
            val destinations = listOf(
                Triple(MainSubScreen.DASHBOARD, "Mein Plan", Icons.Default.CalendarToday),
                Triple(MainSubScreen.DASHBOARD, "Gemeinsam", Icons.Default.PeopleOutline),
                Triple(MainSubScreen.WORKTIME, "Arbeitszeit", Icons.Default.AccessTime)
            )
            destinations.forEach { (destination, title, icon) ->
                NavigationBarItem(
                    selected = sub == destination && (destination != MainSubScreen.DASHBOARD || shared == (title == "Gemeinsam")),
                    onClick = { if (title == "Gemeinsam") onShared() else if (destination == MainSubScreen.DASHBOARD) onTodayClick() else onSubScreenChange(destination) },
                    icon = { Icon(icon, null, Modifier.size(24.dp)) },
                    label = { Text(title, style = MaterialTheme.typography.labelMedium, maxLines = 2) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = colors.onPrimaryContainer,
                        selectedTextColor = accent,
                        indicatorColor = colors.primaryContainer,
                        unselectedIconColor = colors.onSurfaceVariant,
                        unselectedTextColor = colors.onSurfaceVariant
                    )
                )
            }
        }
    }
}

@Composable
fun MainCalendarRail(onWorkTime: () -> Unit, onToday: () -> Unit, onSettings: () -> Unit, onShared: () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxHeight().padding(end = 8.dp), shape = RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp), color = colors.surface) {
        NavigationRail(Modifier.width(88.dp), containerColor = colors.surface, windowInsets = WindowInsets(0, 0, 0, 0)) {
            IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Einstellungen") }
            CurrentCompanyLogo(width = 64.dp, height = 24.dp)
            Spacer(Modifier.weight(1f))
            listOf(
                Triple("Mein Plan", Icons.Default.CalendarToday, onToday),
                Triple("Gemeinsam", Icons.Default.PeopleOutline, onShared),
                Triple("Arbeitszeit", Icons.Default.AccessTime, onWorkTime)
            ).forEachIndexed { index, (title, icon, action) ->
                NavigationRailItem(selected = index == 0, onClick = action,
                    icon = { Icon(icon, null, Modifier.size(24.dp)) },
                    label = { Text(title, style = MaterialTheme.typography.labelSmall, maxLines = 2) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = colors.onPrimaryContainer,
                        selectedTextColor = de.solvex.plansync.ui.theme.readableShiftColor(colors.primary, colors.surface),
                        indicatorColor = colors.primaryContainer,
                        unselectedIconColor = colors.onSurfaceVariant, unselectedTextColor = colors.onSurfaceVariant))
            }
            Spacer(Modifier.weight(1f))
        }
    }
}
