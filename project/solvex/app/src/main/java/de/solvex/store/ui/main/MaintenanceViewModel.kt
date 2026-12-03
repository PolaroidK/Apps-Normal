package de.solvex.store.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.solvex.store.data.MaintenanceRepository
import de.solvex.store.data.MaintenanceState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MaintenanceViewModel @Inject constructor(
    repository: MaintenanceRepository
) : ViewModel() {
    val state: StateFlow<MaintenanceState> = repository.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MaintenanceState.Checking)
}
