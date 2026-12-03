package de.solvex.plansync.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.material3.AppScaffold
import de.solvex.plansync.presentation.theme.PlanSyncTheme

@Composable
fun WearApp(
    initialShiftId: String? = null,
    onShiftViewHandled: () -> Unit = {},
    viewModel: WearPlanViewModel
) {
    val state by viewModel.state.collectAsState()
    var showSettings by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(state.plan.allShifts, initialShiftId) {
        if (initialShiftId != null && state.plan.allShifts.isNotEmpty()) {
            val shift = state.plan.allShifts.find { it.id == initialShiftId }
            if (shift != null) {
                viewModel.jumpToDate(shift.startTime.toLocalDate())
                onShiftViewHandled()
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.syncSelectedDayWithToday()
                viewModel.loadSchedule()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    PlanSyncTheme(themeName = state.plan.themeName) {
        AppScaffold {
            if (showSettings) {
                SettingsScreen(
                    themeName = state.plan.themeName,
                    status = state.plan.status,
                    isSignedIn = state.plan.isSignedIn,
                    pairingError = state.plan.pairingError,
                    onRedeem = viewModel::redeemPairingCode,
                    onBack = { showSettings = false },
                    onRefresh = {
                        viewModel.loadSchedule(force = true)
                        showSettings = false
                    },
                    onUnlink = {
                        viewModel.unlink()
                        showSettings = false
                    }
                )
            } else {
                MainScreen(
                    state = state,
                    onOpenSettings = { showSettings = true },
                    onMoveDay = viewModel::moveSelectedDay
                )
            }
        }
    }
}
