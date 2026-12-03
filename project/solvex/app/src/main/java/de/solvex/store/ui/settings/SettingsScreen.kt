package de.solvex.store.ui.settings

import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.solvex.store.BuildConfig
import androidx.activity.compose.BackHandler
import de.solvex.store.data.ThemeMode
import de.solvex.store.ui.auth.AuthViewModel
import de.solvex.store.ui.main.AppShellHeader
import de.solvex.store.ui.main.shellSubtitle
import de.solvex.store.ui.main.shellTitle
import de.solvex.store.ui.navigation.MainDestination
import de.solvex.store.ui.theme.SolvexTheme
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import de.solvex.store.privacy.PrivacyScreen
import de.solvex.store.ui.store.StoreViewModel.SelfUpdateState
import de.solvex.store.domain.model.phoneChangelog
import de.solvex.store.domain.repository.DownloadStatus

@Composable
fun SettingsScreen(
    userEmail: String?,
    greetingName: String? = null,
    themeMode: ThemeMode = ThemeMode.System,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    changePasswordState: AuthViewModel.ChangePasswordState = AuthViewModel.ChangePasswordState.Idle,
    onChangePasswordClick: (String, String, String) -> Unit = { _, _, _ -> },
    onPasswordStateShown: () -> Unit = {},
    isAdmin: Boolean = false,
    hasWatch: Boolean = false,
    watchStatus: de.solvex.store.ui.store.StoreViewModel.WatchStatus = de.solvex.store.ui.store.StoreViewModel.WatchStatus.Idle,
    onAdminClick: () -> Unit = {},
    selfUpdateState: SelfUpdateState = SelfUpdateState.Idle,
    selfDownloadStatus: DownloadStatus = DownloadStatus.Idle,
    onCheckSelfUpdate: () -> Unit = {},
    onInstallSelfUpdate: () -> Unit = {},
    onLogoutClick: () -> Unit
) {
    var page by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = page != null) { page = null }
    if (page == "Datenschutz") {
        PrivacyScreen(onBack = { page = "Rechtliches" }, inAppShell = true)
        return
    }
    if (page == "Solvex-Update") {
        LaunchedEffect(Unit) { onCheckSelfUpdate() }
        Column(Modifier.fillMaxSize()) {
            de.solvex.store.ui.components.SettingsPageHeader("Solvex-Update") { page = null }


            SolvexUpdateContent(selfUpdateState, selfDownloadStatus, onCheckSelfUpdate, onInstallSelfUpdate, Modifier.weight(1f).padding(horizontal = 20.dp, vertical = 16.dp))
        }
        return
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(Modifier.fillMaxSize()) {
    if (page != null) de.solvex.store.ui.components.SettingsPageHeader(page.orEmpty()) { page = null }
    key(page) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (page == null) {
            AppShellHeader(
                MainDestination.Settings.shellTitle(),
                MainDestination.Settings.shellSubtitle(),
                greetingName = greetingName,
                hasWatch = hasWatch,
                watchStatus = watchStatus
            )
        }
        when (page) {
            "Benutzerkonto" -> {
                Text(userEmail ?: "Nicht angemeldet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Passwort ändern", style = MaterialTheme.typography.titleMedium)
                PasswordChangeFields(changePasswordState, onChangePasswordClick, onPasswordStateShown)
            }
            "Darstellung" -> {
                listOf(ThemeMode.System to "Automatisch", ThemeMode.Light to "Hell", ThemeMode.Dark to "Dunkel").forEach { (mode, label) ->
                    Row(Modifier.fillMaxWidth().selectable(selected = themeMode == mode, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = { onThemeModeChange(mode) }).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = themeMode == mode, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(label)
                    }
                }
            }
            "Über Solvex" -> {
                SettingsInfoItem("App-Version", "${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})")
                SettingsInfoItem("Entwickler", "SolveX Berlin")
            }
            "Rechtliches" -> {
                SettingsLink("Impressum", "Im Browser öffnen", Icons.Rounded.Gavel) {
                    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://solvex-store.web.app/impressum"))
                    runCatching { context.startActivity(intent) }.onFailure {
                        android.widget.Toast.makeText(context, "Kein Browser verfügbar", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
                SettingsLink("Datenschutz", "In der App lesen", Icons.Rounded.PrivacyTip) { page = "Datenschutz" }
            }
            else -> {
                SettingsLink("Solvex-Update", if (selfUpdateState is SelfUpdateState.Available) "Neue Version verfügbar" else "Version ${BuildConfig.VERSION_NAME} · Nach Updates suchen", Icons.Rounded.SystemUpdate) { page = "Solvex-Update" }
                SettingsLink("Darstellung", when (themeMode) { ThemeMode.System -> "Automatisch"; ThemeMode.Light -> "Hell"; ThemeMode.Dark -> "Dunkel" }, Icons.Rounded.Palette) { page = "Darstellung" }
                SettingsLink("Benutzerkonto", userEmail ?: "Nicht angemeldet", Icons.Rounded.Person) { page = "Benutzerkonto" }
                if (isAdmin) SettingsLink("Administration", "Konten anlegen und Rollen vergeben", Icons.Rounded.AdminPanelSettings, onAdminClick)
                SettingsLink("Über Solvex", "Version ${BuildConfig.VERSION_NAME}", Icons.Rounded.Info) { page = "Über Solvex" }
                SettingsLink("Rechtliches", "Impressum und Datenschutz", Icons.Rounded.Gavel) { page = "Rechtliches" }
                TextButton(onClick = onLogoutClick, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary), modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Abmelden")
                }
            }
        }
    }
}

}
}
@Composable
internal fun SolvexUpdateContent(
    state: SelfUpdateState,
    status: DownloadStatus,
    onCheck: () -> Unit,
    onInstall: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
    val compact = maxHeight < 360.dp
    Column(if (compact) Modifier.fillMaxSize().verticalScroll(rememberScrollState()) else Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
    Text("Installiert: ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})", color = MaterialTheme.colorScheme.onSurfaceVariant)
    val busy = status is DownloadStatus.Downloading || status is DownloadStatus.Installing
    Box(if (compact) Modifier.fillMaxWidth().padding(vertical = 24.dp) else Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
    Column(Modifier.fillMaxWidth().then(if (compact) Modifier else Modifier.verticalScroll(rememberScrollState())), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
    Icon(
        when (state) {
            SelfUpdateState.Current -> Icons.Rounded.CheckCircleOutline
            SelfUpdateState.Error -> Icons.Rounded.CloudOff
            else -> Icons.Rounded.SystemUpdate
        }, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary
    )
    if (state == SelfUpdateState.Checking) LinearProgressIndicator(modifier = Modifier.width(160.dp))
    Text(when (state) {
        SelfUpdateState.Idle -> "Prüfe hier, ob eine neue Version von Solvex bereitsteht."
        SelfUpdateState.Checking -> "Solvex-Updates werden geprüft …"
        SelfUpdateState.Current -> "Solvex ist auf dem neuesten Stand."
        SelfUpdateState.Unavailable -> "Für dieses Konto ist derzeit keine Solvex-Version zum Abruf verfügbar."
        SelfUpdateState.Error -> "Die Prüfung ist fehlgeschlagen. Prüfe deine Verbindung und versuche es erneut."
        is SelfUpdateState.Available -> "Version ${state.app.version} (Build ${state.app.versionCode}) ist verfügbar."
    }, style = MaterialTheme.typography.titleMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    val changelog = (state as? SelfUpdateState.Available)?.app?.phoneChangelog().orEmpty()
    if (changelog.isNotBlank()) {
        Text("Das ist neu", style = MaterialTheme.typography.titleMedium)
        Text(changelog, style = MaterialTheme.typography.bodyMedium)
    }
    when (status) {
        is DownloadStatus.Downloading -> {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text("Solvex-Update wird geladen …")
        }
        DownloadStatus.Installing -> Text("Installation läuft. Solvex wird dabei möglicherweise geschlossen.")
        is DownloadStatus.Success -> Text("Das Update ist geladen. Du kannst die Installation fortsetzen.")
        is DownloadStatus.Error -> Text(status.message, color = MaterialTheme.colorScheme.error)
        else -> Unit
    }
    }
    }
    if ((state is SelfUpdateState.Available || status is DownloadStatus.Success) && !busy) {
        Button(onClick = onInstall, modifier = Modifier.fillMaxWidth()) {
            Text(if (status is DownloadStatus.Success) "Installation fortsetzen" else if (status is DownloadStatus.Error) "Update erneut versuchen" else "Solvex aktualisieren")
        }
        Text("Android kann eine Bestätigung verlangen. Nach dem Update kannst du Solvex wieder öffnen.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    OutlinedButton(onClick = onCheck, enabled = state != SelfUpdateState.Checking && !busy, modifier = Modifier.fillMaxWidth()) {
        Text("Nach Updates suchen")
    }
    }
    }
}

@Composable
private fun SettingsLink(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
    }
}

@Composable
private fun PasswordChangeFields(
    changePasswordState: AuthViewModel.ChangePasswordState,
    onChangePasswordClick: (String, String, String) -> Unit,
    onPasswordStateShown: () -> Unit
) {
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var currentVisible by remember { mutableStateOf(false) }
    var newVisible by remember { mutableStateOf(false) }
    var confirmVisible by remember { mutableStateOf(false) }
    
    val isLoading = changePasswordState is AuthViewModel.ChangePasswordState.Loading

    LaunchedEffect(changePasswordState) {
        if (changePasswordState is AuthViewModel.ChangePasswordState.Success) {
            currentPassword = ""
            newPassword = ""
            confirmPassword = ""
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsPasswordField(
            value = currentPassword,
            onValueChange = { currentPassword = it; onPasswordStateShown() },
            label = "Aktuelles Passwort",
            visible = currentVisible,
            onToggleVisibility = { currentVisible = !currentVisible }
        )
        SettingsPasswordField(
            value = newPassword,
            onValueChange = { newPassword = it; onPasswordStateShown() },
            label = "Neues Passwort",
            visible = newVisible,
            onToggleVisibility = { newVisible = !newVisible }
        )
        SettingsPasswordField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it; onPasswordStateShown() },
            label = "Bestätigen",
            visible = confirmVisible,
            onToggleVisibility = { confirmVisible = !confirmVisible }
        )

        if (changePasswordState is AuthViewModel.ChangePasswordState.Error) {
            Text(text = changePasswordState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (changePasswordState is AuthViewModel.ChangePasswordState.Success) {
            Text(text = "Passwort geändert!", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        }

        Button(
            onClick = { onChangePasswordClick(currentPassword, newPassword, confirmPassword) },
            enabled = !isLoading && currentPassword.isNotBlank() && newPassword.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text("Passwort speichern")
            }
        }
    }
}

@Composable
private fun SettingsPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    visible: Boolean,
    onToggleVisibility: () -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        trailingIcon = {
            IconButton(onClick = onToggleVisibility) {
                Icon(imageVector = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = if (visible) "Passwort verbergen" else "Passwort anzeigen")
            }
        },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        // Passwort-Tastatur: keine Wortvorschlaege, keine Autokorrektur, und die
        // Eingabe landet nicht im Woerterbuch der Tastatur.
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
private fun SettingsInfoItem(title: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}

@Preview(showBackground = true)
@Composable
fun SettingsScreenPreview() {
    SolvexTheme {
        SettingsScreen(
            userEmail = "alex@solvex.de",
            onLogoutClick = {}
        )
    }
}
