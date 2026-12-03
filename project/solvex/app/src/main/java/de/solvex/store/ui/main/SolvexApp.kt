package de.solvex.store.ui.main

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.solvex.store.data.ThemeMode
import de.solvex.store.data.UserPreferencesRepository
import de.solvex.store.ui.admin.AdminViewModel
import de.solvex.store.ui.auth.AuthStatus
import de.solvex.store.ui.auth.AuthViewModel
import de.solvex.store.ui.auth.LoginScreen
import de.solvex.store.service.NotificationContract
import de.solvex.store.ui.navigation.AppNavGraph
import de.solvex.store.ui.navigation.MainDestination
import de.solvex.store.ui.navigation.topLevelDestination
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.solvex.store.ui.store.StoreViewModel
import de.solvex.store.ui.theme.SolvexTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.LaunchedEffect
import com.google.firebase.auth.FirebaseAuth
import de.solvex.store.privacy.PrivacyAcknowledgementGate
import de.solvex.store.privacy.PrivacyScreen
import de.solvex.store.privacy.PrivacyViewModel
import de.solvex.store.data.MaintenanceState

/** Wartezeit auf den Katalog, bevor eine angetippte Benachrichtigung aufgibt. */
private const val DEEP_LINK_CATALOG_TIMEOUT_MS = 10_000L

@Composable
fun SolvexApp(
    userPreferencesRepository: UserPreferencesRepository,
    intent: Intent,
    privacyViewModel: PrivacyViewModel = hiltViewModel(),
    maintenanceViewModel: MaintenanceViewModel = hiltViewModel()
) {
    val scope = rememberCoroutineScope()

    val datenschutzBestaetigt by privacyViewModel.acknowledged.collectAsState()
    val privacyReady by privacyViewModel.ready.collectAsState()
    var zeigeErklaerung by remember { mutableStateOf(false) }
    val themeMode by userPreferencesRepository.themeMode.collectAsState(initial = ThemeMode.System)
    val maintenanceState by maintenanceViewModel.state.collectAsState()
    
    var showSplash by remember { mutableStateOf(true) }

    val useDarkMode = when (themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }

    SolvexTheme(darkTheme = useDarkMode) {
        if (showSplash) {
            SolvexSplashScreen(onFinished = { showSplash = false })
        } else if (maintenanceState == MaintenanceState.Checking) {
            SolvexLoadingContent()
        } else if (maintenanceState is MaintenanceState.Enabled) {
            MaintenanceScreen(
                notice = (maintenanceState as MaintenanceState.Enabled).notice
            )
        } else {
            val authViewModel: AuthViewModel = hiltViewModel()
            val authStatus by authViewModel.authStatus.collectAsState()

            when (authStatus) {
                AuthStatus.Loading -> {
                    SolvexLoadingContent()
                }
                AuthStatus.Unauthenticated -> {
                    val loginState by authViewModel.loginState.collectAsState()
                    LoginScreen(
                        loginState = loginState,
                        onLoginClick = { email, password -> authViewModel.login(email, password) }
                    )
                }
                AuthStatus.Authenticated -> {
                    val userId = FirebaseAuth.getInstance().currentUser?.uid
                    LaunchedEffect(userId) { privacyViewModel.syncWithAccount() }
                    if (zeigeErklaerung) {
                        PrivacyScreen(onBack = { zeigeErklaerung = false })
                    } else {
                    AuthenticatedContent(
                        authViewModel = authViewModel,
                        themeMode = themeMode,
                        currentIntent = intent,
                        onThemeModeChange = { next -> 
                            scope.launch { userPreferencesRepository.setThemeMode(next) } 
                        }
                    )
                    PrivacyAcknowledgementGate(
                        visible = privacyReady && !datenschutzBestaetigt,
                        onPrivacyClick = { zeigeErklaerung = true },
                        onAcknowledge = { privacyViewModel.acknowledge() }
                    )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedContent(
    authViewModel: AuthViewModel,
    themeMode: ThemeMode,
    currentIntent: Intent,
    onThemeModeChange: (ThemeMode) -> Unit
) {
    val storeViewModel: StoreViewModel = hiltViewModel()
    val adminViewModel: AdminViewModel = hiltViewModel()
    val isAdmin by authViewModel.isAdmin.collectAsState()
    val hasWatch by storeViewModel.hasWatch.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    
    var mainDestination by remember { 
        mutableStateOf<MainDestination>(MainDestination.Store) 
    }
    val detailDestination = mainDestination as? MainDestination.AppDetail
    val requiresWatch = mainDestination.topLevelDestination() == MainDestination.WatchApps ||
        (detailDestination != null && storeViewModel.allApps.value.any {
            it.app.id == detailDestination.appId && it.isWatchOnlyApp
        })
    val visibleDestination = if (!hasWatch && requiresWatch) {
        detailDestination?.origin?.takeUnless { it.topLevelDestination() == MainDestination.WatchApps }
            ?: MainDestination.Store
    } else mainDestination

    LaunchedEffect(hasWatch, mainDestination) {
        if (mainDestination != visibleDestination) mainDestination = visibleDestination
    }

    // Initial setup
    LaunchedEffect(Unit) {
        authViewModel.bootstrapAdmin()
        storeViewModel.refreshStoreState()
    }

    // Benachrichtigung angetippt: erst den passenden Bereich zeigen, dann – sobald
    // die App im Katalog steht – direkt auf ihre Detailseite wechseln. Der Katalog
    // wird asynchron geladen; ohne das Warten stünde hier "App nicht gefunden".
    LaunchedEffect(currentIntent) {
        if (currentIntent.getStringExtra(NotificationContract.PACKAGE_NAME) == de.solvex.store.BuildConfig.APPLICATION_ID) {
            mainDestination = MainDestination.Settings
            return@LaunchedEffect
        }
        val appId = currentIntent.getStringExtra(NotificationContract.APP_ID)
            ?.takeIf { it.isNotBlank() }

        when (currentIntent.getStringExtra(NotificationContract.NAVIGATE_TO)) {
            NotificationContract.TARGET_UPDATES -> mainDestination = MainDestination.Updates
            NotificationContract.TARGET_STORE -> mainDestination = MainDestination.Store
        }

        if (appId == null) return@LaunchedEffect

        val loaded = withTimeoutOrNull(DEEP_LINK_CATALOG_TIMEOUT_MS) {
            storeViewModel.allApps.first { apps -> apps.any { it.app.id == appId } }
        }
        val app = loaded?.firstOrNull { it.app.id == appId }?.app ?: return@LaunchedEffect
        val origin = if (app.isWatchOnlyApp) {
            if (!storeViewModel.hasWatch.value) return@LaunchedEffect
            MainDestination.WatchApps
        } else mainDestination
        mainDestination = MainDestination.AppDetail(appId, origin)
    }

    // Lifecycle Refresh
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                storeViewModel.refreshStoreState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Broadcast Receiver für App-Events (intern & System)
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val packageName = when (intent?.action) {
                    Intent.ACTION_PACKAGE_ADDED, 
                    Intent.ACTION_PACKAGE_REPLACED, 
                    Intent.ACTION_PACKAGE_REMOVED -> intent.data?.schemeSpecificPart
                    else -> intent?.getStringExtra("package_name")
                }
                val installFailed = intent?.getStringExtra("install_result") == "error"
                
                android.util.Log.d("SolvexApp", "Refresh-Broadcast empfangen: ${intent?.action} für $packageName")
                if (intent?.action == Intent.ACTION_PACKAGE_REMOVED) {
                    storeViewModel.refreshInstalledState()
                } else {
                    storeViewModel.refreshInstalledState(packageName, installFailed)
                }
            }
        }
        
        val filter = IntentFilter().apply {
            // System-Events hinzufügen (Wichtig: Brauchen Daten-Schema)
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addDataScheme("package")
        }

        // Wir brauchen einen zweiten Filter für den internen Broadcast ohne Schema
        val internalFilter = IntentFilter("de.solvex.store.REFRESH_APPS")

        context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        context.registerReceiver(receiver, internalFilter, Context.RECEIVER_NOT_EXPORTED)

        onDispose { context.unregisterReceiver(receiver) }
    }

    MainScreen(
        currentDestination = visibleDestination,
        isAdmin = isAdmin,
        hasWatch = hasWatch,
        onNavigate = { mainDestination = it },
        content = {
            AppNavGraph(
                currentDestination = visibleDestination,
                storeViewModel = storeViewModel,
                authViewModel = authViewModel,
                adminViewModel = adminViewModel,
                isAdmin = isAdmin,
                hasWatch = hasWatch,
                themeMode = themeMode,
                onNavigate = { mainDestination = it },
                onThemeModeChange = onThemeModeChange
            )
        }
    )
}
