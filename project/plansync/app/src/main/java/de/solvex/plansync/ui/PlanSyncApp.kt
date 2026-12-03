package de.solvex.plansync.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.platform.LocalContext
import de.solvex.plansync.repository.AuthRepository
import com.google.firebase.firestore.FirebaseFirestore
import de.solvex.plansync.privacy.PrivacyAcknowledgementGate
import de.solvex.plansync.privacy.PrivacyAcknowledgementRepository
import de.solvex.plansync.privacy.PrivacyScreen
import de.solvex.plansync.ui.screens.*
import kotlinx.coroutines.launch
import de.solvex.plansync.ui.theme.PlanSyncTheme
import de.solvex.plansync.ui.viewmodel.ShiftViewModel
import de.solvex.plansync.wear.WearSyncBridge

@Composable
fun PlanSyncApp(
    initialShiftId: String? = null,
    onShiftViewHandled: () -> Unit = {},
    shiftViewModel: ShiftViewModel = viewModel()
) {
    val themeColor by shiftViewModel.themeColor.collectAsState()
    val isDarkMode by shiftViewModel.isDarkMode.collectAsState()
    val darkTheme = isDarkMode ?: isSystemInDarkTheme()

    val auth = remember { AuthRepository() }
    val session by auth.session.collectAsState()
    DisposableEffect(auth) { onDispose { auth.close() } }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Kein Abhängigkeitscontainer in dieser App; das Repository entsteht hier
    // und lebt so lange wie die Oberfläche.
    val privacyRepository = remember {
        PrivacyAcknowledgementRepository(context, FirebaseFirestore.getInstance())
    }
    val datenschutzBestaetigt by privacyRepository.acknowledged.collectAsState()

    PlanSyncTheme(primaryColor = themeColor, darkTheme = darkTheme) {
        var screen by remember {
            mutableStateOf(if (session == null) "login" else "main")
        }
        var vorherigerBildschirm by remember { mutableStateOf("main") }

        val angemeldeteKennung = session?.uid
        LaunchedEffect(angemeldeteKennung) {
            if (angemeldeteKennung == null && screen == "main") screen = "login"
        }

        // Der Stand des Kontos zieht den lokalen nach: Wer auf einem anderen
        // Gerät schon bestätigt hat, soll nicht erneut gefragt werden.
        LaunchedEffect(angemeldeteKennung) {
            angemeldeteKennung?.let { privacyRepository.syncWithAccount(it) }
        }

        // Bestehende Konten wurden bei der Registrierung noch nicht informiert.
        // Einmalig, nur bestätigbar, ohne Ablehnen-Knopf: Es gibt nichts
        // abzulehnen, und niemand soll Daten verlieren.
        if (angemeldeteKennung != null && !datenschutzBestaetigt && screen == "main") {
            PrivacyAcknowledgementGate(
                visible = true,
                onPrivacyClick = { vorherigerBildschirm = screen; screen = "privacy" },
                onAcknowledge = {
                    scope.launch { privacyRepository.acknowledge(angemeldeteKennung) }
                }
            )
        }

        when (screen) {
            "login" -> LoginScreen(
                onLoginSuccess = { screen = "main" },
                onNavigateToRegister = { screen = "register" },
                onNavigateToForgotPassword = { screen = "forgot_password" }
            )
            "register" -> RegisterScreen(
                onRegisterSuccess = { screen = "main" },
                onBack = { screen = "login" },
                onOpenPrivacy = { vorherigerBildschirm = "register"; screen = "privacy" },
                onPrivacyAcknowledged = {
                    scope.launch { privacyRepository.acknowledge(angemeldeteKennung) }
                }
            )
            "privacy" -> PrivacyScreen(
                onBack = { screen = vorherigerBildschirm }
            )
            "forgot_password" -> ForgotPasswordScreen(
                onBack = { screen = "login" }
            )
            "main" -> MainScreen(
                viewModel = shiftViewModel,
                initialShiftId = initialShiftId,
                onShiftViewHandled = onShiftViewHandled,
                onLogout = {
                    WearSyncBridge.clearSnapshot(context.applicationContext)
                    auth.signOut()
                    screen = "login"
                }
            )
        }
    }
}
