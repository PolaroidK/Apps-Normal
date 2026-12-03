package de.solvex.bellacucina.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.solvex.bellacucina.data.*
import de.solvex.bellacucina.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Karte "Konto & Synchronisierung" im Infobildschirm.
 *
 * Lag bis zuletzt in einer Datei namens AccountScreen.kt und war dadurch schwer zu
 * finden: sie enthielt nie einen Bildschirm, sondern genau diese eine Karte, die
 * [de.solvex.bellacucina.ui.screens.ImpressumScreen] einbindet. Hier stehen die
 * Anmeldung, der Anzeigename und die Haushaltsverknüpfung per Sync-Code.
 */
@Composable
fun KontoSyncKarte(
    currentEmail: String?,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String) -> Unit,
    onLogout: () -> Unit,
    onOpenPrivacy: () -> Unit = {},
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isRegisterMode by remember { mutableStateOf(false) }
    
    var generatedCode by remember { mutableStateOf<String?>(null) }
    var inputCode by remember { mutableStateOf("") }
    var isSyncLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val isLoggedIn = currentEmail != null
    var datenschutzGelesen by remember { mutableStateOf(false) }

    // Beim Anmelden gibt es nichts zu bestaetigen -- informiert wurde damals,
    // als das Konto entstand. Das Haekchen gehoert nur vor das Anlegen.
    val canSubmit = email.isNotBlank() && password.length >= 6 && !isBusy &&
        (!isRegisterMode || datenschutzGelesen)
    
    var displayName by remember { mutableStateOf("") }
    var isEditingName by remember { mutableStateOf(false) }
    var showDisconnectDialog by remember { mutableStateOf(false) }
    // Zaehlt hoch, wenn die Haushaltszuordnung sich aendert - damit die Anzeige
    // "Sync aktiv" ohne Bildschirmwechsel nachzieht.
    var haushaltStand by remember { mutableIntStateOf(0) }

    LaunchedEffect(currentEmail) {
        if (currentEmail != null) displayName = KontoRepository.anzeigename()
    }

    Column(modifier = Modifier.padding(12.dp)) {
        // --- Benutzer-Status Header (Immer sichtbar) ---
        Surface(
            color = if (isLoggedIn) BrandPrimary.copy(alpha = 0.05f) else BrandFavorite.copy(alpha = 0.05f),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .background((if (isLoggedIn) BrandPrimary else BrandFavorite).copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isLoggedIn) Icons.Default.CheckCircle else Icons.Default.Cancel,
                        contentDescription = null,
                        tint = if (isLoggedIn) BrandPrimary else BrandFavorite,
                        modifier = Modifier.size(28.dp)
                    )
                }
                
                Spacer(Modifier.width(16.dp))
                
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isLoggedIn) "Angemeldet als" else "Konto-Status",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = (if (isLoggedIn) BrandPrimary else BrandFavorite).copy(alpha = 0.7f)
                    )
                    
                    if (isLoggedIn) {
                        if (isEditingName) {
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                singleLine = true,
                                textStyle = LocalTextStyle.current.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                trailingIcon = {
                                    IconButton(onClick = {
                                        isEditingName = false
                                        scope.launch {
                                            try {
                                                KontoRepository.setzeAnzeigename(displayName)
                                                snackbarHostState.showSnackbar("Name aktualisiert")
                                            } catch (_: Exception) {
                                                snackbarHostState.showSnackbar("Fehler beim Speichern")
                                            }
                                        }
                                    }) {
                                        Icon(Icons.Default.Save, null, tint = BrandPrimary)
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = BrandInk,
                                    unfocusedTextColor = BrandInk,
                                    focusedBorderColor = BrandPrimary,
                                    unfocusedBorderColor = BrandAccent.copy(alpha = 0.3f)
                                )
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = displayName.ifBlank { currentEmail },
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black,
                                    color = BrandInk
                                )
                                IconButton(onClick = { isEditingName = true }, modifier = Modifier.size(32.dp).padding(start = 4.dp)) {
                                    Icon(Icons.Default.Edit, null, tint = BrandPrimary.copy(alpha = 0.4f), modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                        
                        var haushaltActive by remember { mutableStateOf(false) }
                        LaunchedEffect(currentEmail, haushaltStand) {
                            haushaltActive = KontoRepository.teiltHaushalt()
                        }
                        
                        if (haushaltActive) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = BrandPrimary.copy(alpha = 0.1f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Text(
                                        text = "PARTNER-SYNC AKTIV",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 0.5.sp,
                                        color = BrandPrimary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Trennen",
                                    fontSize = 11.sp,
                                    color = BrandFavorite.copy(alpha = 0.7f),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .clickable { showDisconnectDialog = true }
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Nicht angemeldet",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = BrandInk
                        )
                    }
                }
            }
        }

        if (isLoggedIn) {
            // --- Partner-Synchronisierung Sektion ---
            Text(
                text = "Partner-Synchronisierung",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = BrandInk,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Text(
                text = "Teilt eure favorisierten Rezepte. Beim Beitritt siehst du die gemeinsame Auswahl; deine persönliche Auswahl bleibt für später erhalten.",
                fontSize = 13.sp,
                color = BrandInk.copy(alpha = 0.6f),
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 16.dp)
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = BrandSurface),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, BrandAccent.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    if (generatedCode != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "Dein Einladungs-Code",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandPrimary,
                                letterSpacing = 1.sp
                            )
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                color = BrandPrimary.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = generatedCode!!,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 6.sp,
                                    color = BrandInk,
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                                )
                            }
                            Text(
                                "Gültig für 15 Minuten",
                                fontSize = 10.sp,
                                color = BrandInk.copy(alpha = 0.4f),
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    } else {
                        Button(
                            onClick = {
                                scope.launch {
                                    generatedCode = try {
                                        KontoRepository.erstelleSyncCode()
                                    } catch (_: Exception) {
                                        snackbarHostState.showSnackbar("Der Code konnte nicht erstellt werden")
                                        null
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary.copy(alpha = 0.1f), contentColor = BrandPrimary)
                        ) {
                            Icon(Icons.Default.PersonAdd, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Partner einladen", fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputCode,
                            onValueChange = { if (it.length <= 6) inputCode = it.filter { c -> c.isDigit() } },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("6-stelligen Code eingeben", fontSize = 13.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = BrandInk,
                                unfocusedTextColor = BrandInk,
                                focusedBorderColor = BrandPrimary,
                                unfocusedBorderColor = BrandAccent.copy(alpha = 0.4f)
                              )
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        FilledIconButton(
                            onClick = {
                                if (inputCode.length == 6) {
                                    isSyncLoading = true
                                    scope.launch {
                                        try {
                                            val success = KontoRepository.verbindeHaushalt(inputCode)
                                            snackbarHostState.showSnackbar(if (success) "Erfolgreich verbunden!" else "Code ungültig")
                                            if (success) {
                                                inputCode = ""
                                                haushaltStand++
                                            }
                                        } catch (_: Exception) {
                                            snackbarHostState.showSnackbar("Fehler beim Verknüpfen")
                                        } finally {
                                            isSyncLoading = false
                                        }
                                    }
                                }
                            },
                            enabled = inputCode.length == 6 && !isSyncLoading,
                            modifier = Modifier.size(54.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = BrandPrimary.copy(alpha = 0.1f),
                                disabledContainerColor = BrandAccent.copy(alpha = 0.1f)
                            )
                        ) {
                            if (isSyncLoading) {
                                CircularProgressIndicator(color = BrandPrimary, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    Icons.Default.Link, 
                                    null, 
                                    tint = if (inputCode.length == 6) BrandInk else BrandInk.copy(alpha = 0.3f)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            OutlinedButton(
                onClick = onLogout,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BrandInk.copy(alpha = 0.15f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandInk.copy(alpha = 0.6f))
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(12.dp))
                Text("Vom Konto abmelden", fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            
            if (showDisconnectDialog) {
                AlertDialog(
                    onDismissRequest = { showDisconnectDialog = false },
                    title = { Text("Synchronisierung trennen?") },
                    text = { Text("Möchtest du die Verbindung zum gemeinsamen Haushalt wirklich aufheben? Danach siehst du wieder deine persönliche Favoritenauswahl. Die gemeinsamen Favoriten bleiben für den Haushalt erhalten.") },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    KontoRepository.trenneHaushalt()
                                    showDisconnectDialog = false
                                    haushaltStand++
                                    snackbarHostState.showSnackbar("Synchronisierung getrennt")
                                }
                            }
                        ) {
                            Text("Trennen", color = BrandFavorite)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDisconnectDialog = false }) {
                            Text("Abbrechen")
                        }
                    }
                )
            }
        } else {
            val selectedTabIndex = if (isRegisterMode) 1 else 0
            SecondaryTabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = Color.Transparent,
                contentColor = BrandPrimary,
                indicator = {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(selectedTabIndex),
                        color = BrandPrimary
                    )
                },
                divider = {}
            ) {
                Tab(selected = !isRegisterMode, onClick = { isRegisterMode = false }) {
                    Text("Login", modifier = Modifier.padding(12.dp), fontWeight = if (!isRegisterMode) FontWeight.Bold else FontWeight.Normal)
                }
                Tab(selected = isRegisterMode, onClick = { isRegisterMode = true }) {
                    Text("Registrieren", modifier = Modifier.padding(12.dp), fontWeight = if (isRegisterMode) FontWeight.Bold else FontWeight.Normal)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("E-Mail Adresse") },
                placeholder = { Text("beispiel@mail.de") },
                leadingIcon = { Icon(Icons.Default.Email, null, modifier = Modifier.size(20.dp)) },
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = BrandInk,
                    unfocusedTextColor = BrandInk,
                    focusedContainerColor = BrandSurface.copy(alpha = 0.5f),
                    unfocusedContainerColor = BrandSurface.copy(alpha = 0.3f),
                    focusedBorderColor = BrandPrimary,
                    unfocusedBorderColor = BrandAccent.copy(alpha = 0.5f)
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Passwort") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Password
                ),
                leadingIcon = { Icon(Icons.Default.Lock, null, modifier = Modifier.size(20.dp)) },
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = BrandInk,
                    unfocusedTextColor = BrandInk,
                    focusedContainerColor = BrandSurface.copy(alpha = 0.5f),
                    unfocusedContainerColor = BrandSurface.copy(alpha = 0.3f),
                    focusedBorderColor = BrandPrimary,
                    unfocusedBorderColor = BrandAccent.copy(alpha = 0.5f)
                )
            )

            if (isRegisterMode && password.isNotEmpty() && password.length < 6) {
                Text(
                    text = "Mindestens 6 Zeichen erforderlich",
                    fontSize = 12.sp,
                    color = BrandFavorite,
                    modifier = Modifier.padding(start = 8.dp, top = 4.dp)
                )
            }

            if (isRegisterMode) {
                Spacer(modifier = Modifier.height(12.dp))
                // Bestaetigt, gelesen zu haben -- keine Einwilligung.
                // Rechtsgrundlage ist Art. 6 Abs. 1 lit. b DSGVO; eine
                // Einwilligung waere frei widerrufbar und die App danach
                // funktionsunfaehig. Das Kaestchen beginnt leer.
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
                        TextButton(
                            onClick = onOpenPrivacy,
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("Datenschutzerklärung öffnen")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = { if (isRegisterMode) onRegister(email, password) else onLogin(email, password) },
                enabled = canSubmit,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary)
            ) {
                if (isBusy) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text(if (isRegisterMode) "Konto erstellen" else "Jetzt einloggen", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
