package de.solvex.store.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface MainDestination {
    @Serializable
    data object Store : MainDestination
    @Serializable
    data object WatchApps : MainDestination
    @Serializable
    data class AppDetail(val appId: String, val origin: MainDestination = Store) : MainDestination
    @Serializable
    data object Updates : MainDestination
    @Serializable
    data object Installed : MainDestination
    @Serializable
    data object Admin : MainDestination
    @Serializable
    data object Settings : MainDestination
}

fun MainDestination.topLevelDestination(): MainDestination = when (this) {
    is MainDestination.AppDetail -> origin.topLevelDestination()
    MainDestination.Admin -> MainDestination.Settings
    else -> this
}
