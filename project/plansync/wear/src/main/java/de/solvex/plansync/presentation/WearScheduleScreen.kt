package de.solvex.plansync.presentation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import de.solvex.plansync.data.WorkTimeRule
import de.solvex.plansync.data.Shift

@Composable
internal fun MainScreen(
    state: WearUiState,
    onOpenSettings: () -> Unit,
    onMoveDay: (Long) -> Unit
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()

    // `Shift.startTime` rechnet bei jedem Zugriff aus dem Zeitstempel. Ohne
    // dieses `remember` liefe die Umrechnung bei jeder Neuzeichnung über die
    // gesamte Liste, nur um denselben Tag erneut herauszusuchen.
    val shiftsOfDay = remember(state.plan.allShifts, state.selectedDate) {
        state.plan.allShifts.filter { it.startTime.toLocalDate() == state.selectedDate }
    }
    val myShift = remember(shiftsOfDay, state.plan.myUid) {
        shiftsOfDay.firstOrNull { it.userId == state.plan.myUid }
    }
    val partnerShift = remember(shiftsOfDay, state.plan.myUid) {
        shiftsOfDay.firstOrNull { it.userId.isNotBlank() && it.userId != state.plan.myUid }
    }

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Einstellungen",
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    ) { contentPadding ->
        TransformingLazyColumn(
            contentPadding = contentPadding,
            state = listState,
            modifier = Modifier.fillMaxSize()
        ) {
            item { DayHeader(state.selectedDate, state.plan.status, state.plan.isSignedIn, onMoveDay) }

            if (state.plan.hasSchedule) {
                item {
                    ShiftCard(
                        title = state.plan.profileName.ifBlank { "Ich" },
                        workRule = myShift?.let { WorkTimeRule.resolve(state.plan.workRules,it.startTime.toLocalDate(),state.plan.baseline) },
                        shift = myShift,
                        company = state.plan.company,
                        spec = transformationSpec
                    )
                }
                item {
                    ShiftCard(
                        title = state.plan.partnerName.ifBlank { "Partner" },
                        shift = partnerShift,
                        company = state.plan.company,
                        spec = transformationSpec
                    )
                }
            }

        }
    }
}
