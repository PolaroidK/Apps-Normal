package de.solvex.store.ui.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.solvex.store.ui.main.AppShellHeader
import de.solvex.store.ui.main.shellSubtitle
import de.solvex.store.ui.main.shellTitle
import de.solvex.store.ui.navigation.MainDestination
import de.solvex.store.ui.theme.SolvexTheme

private val roleLabels = mapOf(
    "user" to "Benutzer",
    "admin" to "Administrator"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminUserManagementScreen(
    uiState: AdminViewModel.AdminUiState,
    greetingName: String? = null,
    hasWatch: Boolean = false,
    watchStatus: de.solvex.store.ui.store.StoreViewModel.WatchStatus = de.solvex.store.ui.store.StoreViewModel.WatchStatus.Idle,
    onCreateUser: (String, String, String, String) -> Unit,
    onResetState: () -> Unit,
    onBackClick: () -> Unit = {}
) {
    var email by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("user") }
    var passwordVisible by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState) {
        if (uiState is AdminViewModel.AdminUiState.Success) {
            email = ""
            name = ""
            password = ""
            passwordVisible = false
            role = "user"
            snackbarHostState.showSnackbar("Benutzer erfolgreich angelegt")
            onResetState()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { de.solvex.store.ui.components.SettingsPageHeader("Administration", onBackClick) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppShellHeader(
                title = MainDestination.Admin.shellTitle(),
                subtitle = MainDestination.Admin.shellSubtitle(),
                greetingName = greetingName,
                hasWatch = hasWatch,
                watchStatus = watchStatus
            )

            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Interner Name (optional)") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                supportingText = { Text("Nur für Administratoren sichtbar.") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = MaterialTheme.shapes.medium
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("E-Mail") },
                leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = MaterialTheme.shapes.medium
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Passwort") },
                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                // Passwort-Tastatur: keine Wortvorschlaege, keine Autokorrektur, und die
                // Eingabe landet nicht im Woerterbuch der Tastatur.
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = MaterialTheme.shapes.medium
            )

            Spacer(modifier = Modifier.height(16.dp))

            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = roleLabels[role] ?: "Benutzer",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Rolle") },
                    leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    shape = MaterialTheme.shapes.medium
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    roleLabels.forEach { (value, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                role = value
                                expanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            if (uiState is AdminViewModel.AdminUiState.Error) {
                Text(
                    text = uiState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            Button(
                onClick = { onCreateUser(email, password, role, name) },
                modifier = Modifier.fillMaxWidth(),
                enabled = uiState !is AdminViewModel.AdminUiState.Loading,
                shape = MaterialTheme.shapes.medium
            ) {
                if (uiState is AdminViewModel.AdminUiState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Benutzer erstellen")
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun AdminUserManagementScreenPreview() {
    SolvexTheme {
        AdminUserManagementScreen(
            uiState = AdminViewModel.AdminUiState.Idle,
            onCreateUser = { _, _, _, _ -> },
            onResetState = {}
        )
    }
}
