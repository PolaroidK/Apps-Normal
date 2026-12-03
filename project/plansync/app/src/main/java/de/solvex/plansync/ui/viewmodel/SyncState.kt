package de.solvex.plansync.ui.viewmodel

enum class SyncConnectionState(val label: String) {
    CONNECTING("Synchronisiere"),
    LIVE("Live verbunden"),
    LOCAL("Lokal bereit"),
    ERROR("Verbindung prüfen")
}

enum class SyncCodeState(val label: String) {
    LOADING("Code wird geprüft"),
    ACTIVE("Code aktiv"),
    REFRESHING("Code wird erneuert"),
    ERROR("Code prüfen")
}
