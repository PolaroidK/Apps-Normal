package de.solvex.store.domain.model

data class AppModel(
    val id: String = "",
    val appName: String = "",
    val packageName: String = "",
    val wearPackageName: String = "",
    val version: String = "",
    val description: String = "",
    val apkUrl: String = "",
    val wearApkUrl: String = "",
    val iconUrl: String = "",
    val screenshots: List<String> = emptyList(),
    val changelog: String = "",
    val releaseDate: Long = 0L,
    val versionCode: Long = 0L,
    val wearVersion: String = "",
    val wearVersionCode: Long = 0L,
    val releaseChannel: String = "Stabil",
    // Standardwert aus der kanonischen Kategorieliste des Web-Dashboards.
    // Gespeicherte Werte sind seit der Normalisierung immer kanonisch und
    // werden unverändert angezeigt.
    val category: String = "Produktivität",
    /**
     * Bereich mit eingeschränktem Zugang. Leerer Text heißt: für alle sichtbar.
     * Sonst sehen den Eintrag nur Konten, die für diesen Bereich freigeschaltet
     * sind; die Firestore-Regeln setzen das durch.
     */
    val areaId: String = "",
    /**
     * Name des Bereichs, für die Überschrift im Store.
     *
     * Er liegt am Eintrag und wird nicht aus dem Bereichsdokument gelesen: Dieses
     * darf ein Mitglied nicht lesen, dort stehen die Adressen der anderen. Die
     * Cloud Function syncAppAreaMembers zieht eine Umbenennung nach.
     */
    val areaName: String = "",
    val publisherId: String = "",
    val publisherName: String = "Solvex",
    val publisherAvatarUrl: String = "",
    val supportedDevices: List<String> = emptyList(),
    val averageRating: Double = 0.0,
    val ratingCount: Int = 0,
    // Ältere Handy-APKs werten dieses Feld aus. Der aktuelle Katalog nutzt die Uhr-APK.
    val watchOnly: Boolean = false
) {
    val offersWatchInstallation: Boolean
        get() = wearApkUrl.isNotBlank() && wearApkUrl != "pending"

    val isWatchOnlyApp: Boolean
        get() = apkUrl.isBlank() && offersWatchInstallation
}
