package de.solvex.plansync.repository

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AccountSession(val uid: String, val displayName: String?, val email: String?)

class AuthRepository : AutoCloseable {
    private val auth = FirebaseAuth.getInstance()
    private val mutableSession = MutableStateFlow(snapshot())
    val session = mutableSession.asStateFlow()
    val currentUid: String? get() = auth.currentUser?.uid
    private fun snapshot() = auth.currentUser?.let { AccountSession(it.uid, it.displayName, it.email) }
    private val listener = FirebaseAuth.AuthStateListener { mutableSession.value = snapshot() }
    init { auth.addAuthStateListener(listener) }
    fun signOut() = auth.signOut()
    override fun close() = auth.removeAuthStateListener(listener)
}
