package de.solvex.store.privacy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/**
 * Bindeglied zwischen Oberflaeche und [PrivacyAcknowledgementRepository].
 *
 * Die Kennung des angemeldeten Kontos wird hier geholt und nicht von aussen
 * hereingereicht: Der Aufrufer soll den Vermerk anstossen koennen, ohne wissen
 * zu muessen, unter welcher Kennung er abgelegt wird.
 */
@HiltViewModel
class PrivacyViewModel @Inject constructor(
    private val repository: PrivacyAcknowledgementRepository,
) : ViewModel() {

    val acknowledged: StateFlow<Boolean> = repository.acknowledged
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()
    private var syncJob: Job? = null

    fun syncWithAccount() {
        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return
        syncJob?.cancel()
        _ready.value = false
        syncJob = viewModelScope.launch {
            withTimeoutOrNull(4_000) { repository.syncWithAccount(userId) }
            _ready.value = true
        }
    }

    fun acknowledge() {
        viewModelScope.launch {
            repository.acknowledge(FirebaseAuth.getInstance().currentUser?.uid)
        }
    }
}
