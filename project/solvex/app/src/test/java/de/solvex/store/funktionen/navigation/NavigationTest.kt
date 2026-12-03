package de.solvex.store.funktionen.navigation

import de.solvex.store.domain.model.*
import de.solvex.store.ui.navigation.MainDestination
import de.solvex.store.ui.navigation.topLevelDestination
import de.solvex.store.ui.navigation.filteredCatalogState
import de.solvex.store.ui.store.StoreViewModel
import org.junit.Assert.assertEquals
import org.junit.Test

class NavigationTest {
    @Test fun detailsRetainEachOrigin() {
        listOf(MainDestination.Store, MainDestination.Installed, MainDestination.WatchApps, MainDestination.Updates).forEach { origin ->
            val detail = MainDestination.AppDetail("sample", origin)
            assertEquals(origin, detail.origin)
            assertEquals(origin, detail.topLevelDestination())
        }
    }
    @Test fun adminBelongsToAccount() {
        assertEquals(MainDestination.Settings, MainDestination.Admin.topLevelDestination())
    }
    @Test fun emptyUpdateListDoesNotHideLoadingOrErrors() {
        val error = StoreViewModel.StoreUiState.Error("offline")
        assertEquals(error, filteredCatalogState(error, emptyList(), false))
        assertEquals(StoreViewModel.StoreUiState.Loading, filteredCatalogState(StoreViewModel.StoreUiState.Empty, emptyList(), true))
    }
}
