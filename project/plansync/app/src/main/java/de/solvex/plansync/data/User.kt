package de.solvex.plansync.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp

data class User(
    val uid: String = "",
    val email: String = "",
    val name: String = "",
    val company: String = "DB Sicherheit",
    val weeklyHours: Double = 40.0,
    val workingDaysPerWeek: Int = 5,
    val state: String = "Berlin",
    val syncGroupId: String? = null,
    val role: String = "employee",
    val status: String = "active",
    val fcmToken: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
