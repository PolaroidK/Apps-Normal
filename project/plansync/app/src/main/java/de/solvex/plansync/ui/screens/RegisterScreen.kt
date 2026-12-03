package de.solvex.plansync.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import de.solvex.plansync.repository.AuthenticationService

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    onRegisterSuccess: () -> Unit,
    onBack: () -> Unit,
    onOpenPrivacy: () -> Unit = {},
    // Das Häkchen steht, bevor es ein Konto gibt. Ohne diesen Vermerk begrüßt
    // der Nachgang-Hinweis den frisch Registrierten mit derselben Frage, die
    // er gerade beantwortet hat.
    onPrivacyAcknowledged: () -> Unit = {}
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var selectedCompany by remember { mutableStateOf<String?>(null) }
    var datenschutzGelesen by remember { mutableStateOf(false) }
    var weeklyHours by remember { mutableStateOf("") }
    var workingDaysPerWeek by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    
    var customCompany by remember { mutableStateOf("") }
    val companies = de.solvex.plansync.data.PlanSyncCompany.all

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Registrierung") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val commonColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = name, 
                onValueChange = { name = it }, 
                label = { Text("Dein Name") }, 
                modifier = Modifier.fillMaxWidth(),
                colors = commonColors,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )
            
            Text("Dein Unternehmen:", style = MaterialTheme.typography.labelLarge)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                companies.forEach { company ->
                    FilterChip(
                        selected = selectedCompany == company,
                        onClick = { selectedCompany = company },
                        label = { Text(company) }
                    )
                }
            }

            if (selectedCompany == de.solvex.plansync.data.PlanSyncCompany.OTHER) {
                OutlinedTextField(value = customCompany, onValueChange = { customCompany = it.take(60) }, label = { Text("Firmenname") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
            OutlinedTextField(
                value = weeklyHours,
                onValueChange = { weeklyHours = it },
                label = { Text("Wochenstunden *") },
                modifier = Modifier.fillMaxWidth(),
                colors = commonColors,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
            )

            OutlinedTextField(
                value = workingDaysPerWeek,
                onValueChange = { if (it.isEmpty() || (it.toIntOrNull() != null && it.toInt() in 1..(if (selectedCompany == de.solvex.plansync.data.PlanSyncCompany.OTHER) 7 else 6))) workingDaysPerWeek = it },
                label = { Text(if (selectedCompany == de.solvex.plansync.data.PlanSyncCompany.OTHER) "Arbeitstage pro Woche (1-7) *" else "Arbeitstage pro Woche (1-6) *") },
                modifier = Modifier.fillMaxWidth(),
                colors = commonColors,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
            )

            Text(
                text = "Diese Angaben werden für deine Monatsstunden benötigt und können später im Profil geändert werden.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
            
            OutlinedTextField(
                value = email, 
                onValueChange = { email = it }, 
                label = { Text("E-Mail") }, 
                modifier = Modifier.fillMaxWidth(),
                colors = commonColors,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)
            )
            OutlinedTextField(
                value = password, 
                onValueChange = { password = it }, 
                label = { Text("Passwort") }, 
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                colors = commonColors,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password, 
                    imeAction = ImeAction.Done,
                    autoCorrectEnabled = false
                ),
                supportingText = { Text("Min. 12 Zeichen, Großbuchstabe, Zahl, Sonderzeichen") }
            )
            
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            if (errorText != null) {
                Text(errorText!!, color = MaterialTheme.colorScheme.error)
            }

            // Bestaetigt, gelesen zu haben -- keine Einwilligung. Rechtsgrundlage
            // ist Art. 6 Abs. 1 lit. b DSGVO; eine Einwilligung waere frei
            // widerrufbar und die App danach funktionsunfaehig. Das Kaestchen
            // beginnt leer: Ein vorbelegtes belegt nur, dass niemand es
            // weggeklickt hat.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = datenschutzGelesen,
                    onCheckedChange = { datenschutzGelesen = it }
                )
                Column {
                    Text(
                        "Ich habe die Datenschutzerklärung gelesen.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    TextButton(onClick = onOpenPrivacy, contentPadding = PaddingValues(0.dp)) {
                        Text("Datenschutzerklärung öffnen")
                    }
                }
            }

            Button(
                onClick = {
                    val passwordErrors = getPasswordValidationErrors(password)
                    if (passwordErrors.isNotEmpty()) {
                        errorText = "Passwort prüfen: ${passwordErrors.joinToString(", ")}."
                        return@Button
                    }
                    if (email.isBlank() || !email.contains("@")) {
                        errorText = "Bitte gib eine gültige E-Mail-Adresse ein."
                        return@Button
                    }
                    if (name.isBlank()) {
                        errorText = "Bitte Namen eingeben."
                        return@Button
                    }
                    if (selectedCompany == null) {
                        errorText = "Bitte wähle dein Unternehmen aus."
                        return@Button
                    }
                    if (selectedCompany == de.solvex.plansync.data.PlanSyncCompany.OTHER && !de.solvex.plansync.data.PlanSyncCompany.isValidCustomName(customCompany)) {
                        errorText = "Bitte gib einen eigenen Firmennamen ein."
                        return@Button
                    }
                    val parsedWeeklyHours = weeklyHours.toDoubleOrNull()
                    if (parsedWeeklyHours == null || parsedWeeklyHours <= 0.0) {
                        errorText = "Bitte gib deine Wochenstunden ein."
                        return@Button
                    }
                    val parsedWorkingDays = workingDaysPerWeek.toIntOrNull()
                    if (parsedWorkingDays == null || parsedWorkingDays !in 1..(if (selectedCompany == de.solvex.plansync.data.PlanSyncCompany.OTHER) 7 else 6)) {
                        errorText = "Bitte gib deine Arbeitstage pro Woche ein."
                        return@Button
                    }
                    
                    isLoading = true
                    AuthenticationService.register(email, password, name,
                        if (selectedCompany == de.solvex.plansync.data.PlanSyncCompany.OTHER) customCompany.trim() else selectedCompany!!,
                        parsedWeeklyHours, parsedWorkingDays) { success, message ->
                        isLoading = false
                        if (success) { onPrivacyAcknowledged(); onRegisterSuccess() } else errorText = message
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading && datenschutzGelesen
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Konto erstellen")
                }
            }
        }
    }
}

fun validatePassword(password: String): Boolean {
    return getPasswordValidationErrors(password).isEmpty()
}

fun getPasswordValidationErrors(password: String): List<String> {
    val errors = mutableListOf<String>()
    if (password.length < 12) errors += "mindestens 12 Zeichen"
    if (!password.any { it.isUpperCase() }) errors += "ein Großbuchstabe"
    if (!password.any { it.isDigit() }) errors += "eine Zahl"
    if (!password.any { !it.isLetterOrDigit() }) errors += "ein Sonderzeichen"

    for (i in 0 until password.length - 3) {
        if (password[i] == password[i+1] && password[i] == password[i+2] && password[i] == password[i+3]) {
            errors += "keine vier gleichen Zeichen hintereinander"
            break
        }
    }
    return errors
}
