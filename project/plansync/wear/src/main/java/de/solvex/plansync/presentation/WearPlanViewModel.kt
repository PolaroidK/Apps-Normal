package de.solvex.plansync.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.solvex.plansync.data.WearPlanSource
import de.solvex.plansync.data.WearPlanState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class WearUiState(val plan: WearPlanState = WearPlanState(), val selectedDate: LocalDate = LocalDate.now())

class WearPlanViewModel(private val repository: WearPlanSource) : ViewModel() {
    private val selectedDate = MutableStateFlow(LocalDate.now())
    val state = combine(repository.state, selectedDate) { plan, day -> WearUiState(plan, day) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, WearUiState(repository.state.value))
    fun loadSchedule(force: Boolean = false) = repository.loadSchedule(force)
    fun redeemPairingCode(code: String) = repository.redeemPairingCode(code)
    fun unlink() = repository.unlink()
    fun moveSelectedDay(days: Long) { selectedDate.value = selectedDate.value.plusDays(days) }
    fun jumpToDate(date: LocalDate) { selectedDate.value = date }
    fun syncSelectedDayWithToday() {
        val today = LocalDate.now()
        if (selectedDate.value.isBefore(today)) selectedDate.value = today
    }
    override fun onCleared() { repository.close() }
}
