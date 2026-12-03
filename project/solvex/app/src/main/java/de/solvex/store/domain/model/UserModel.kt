package de.solvex.store.domain.model

data class UserModel(
    val uid: String = "",
    val email: String = "",
    val role: String = "user"
) {
    val isAdmin: Boolean get() = role == "admin"
}
