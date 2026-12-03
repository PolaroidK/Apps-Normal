package de.solvex.plansync.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.solvex.plansync.data.Shift
import java.time.LocalDate

import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShiftList(
    shifts: List<Shift>, 
    currentUserId: String,
    currentUserName: String = "Ich",
    holidays: Map<LocalDate, String> = emptyMap(),
    showDates: Boolean = false,
    onShiftClick: (Shift) -> Unit = {}
) {
    val listState = rememberLazyListState()
    val dateFormatter = DateTimeFormatter.ofPattern("EEEE, dd.MM", Locale.GERMAN)

    if (shifts.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Keine Schichten für diesen Zeitraum.")
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(shifts.sortedWith(compareBy<Shift> { it.userId != currentUserId }.thenBy { it.startTime })) { shift ->
                val date = shift.startTime.toLocalDate()
                val isHoliday = holidays.containsKey(date)
                
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (showDates) {
                        Text(
                            text = date.format(dateFormatter),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(bottom = 4.dp, start = 4.dp)
                        )
                    }
                    Box(modifier = Modifier.clickable { onShiftClick(shift) }) {
                        ShiftCard(
                            shift = shift,
                            isCurrentUser = shift.userId == currentUserId,
                            currentUserName = currentUserName,
                            isHoliday = isHoliday
                        )
                    }
                }
            }
        }
    }
}
