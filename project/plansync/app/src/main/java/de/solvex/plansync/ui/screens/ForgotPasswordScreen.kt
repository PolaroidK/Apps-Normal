package de.solvex.plansync.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.solvex.plansync.repository.AuthenticationService

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForgotPasswordScreen(
    onBack: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var step by remember { mutableIntStateOf(1) }
    var errorText by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Passwort zurücksetzen") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(24.dp).fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (step == 1) {
                Text("Gib deine E-Mail-Adresse ein, um einen Link zum Zurücksetzen deines Passworts zu erhalten.")
                OutlinedTextField(
                    value = email, 
                    onValueChange = { email = it }, 
                    label = { Text("E-Mail") }, 
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    )
                )
                Button(onClick = {
                    if (email.isNotBlank()) {
                        AuthenticationService.resetPassword(email) { success ->
                            if (success) step = 3 else errorText = "Der Link konnte nicht gesendet werden. Bitte prüfe Adresse und Verbindung."
                        }
                    } else {
                        errorText = "Bitte E-Mail eingeben."
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Link senden") }
            } else {
                Text("E-Mail gesendet!", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                Text("Überprüfe dein Postfach. Wir haben dir einen Link zum Zurücksetzen deines Passworts geschickt.")
                Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Zum Login") }
            }

            if (errorText != null) {
                Text(errorText!!, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
