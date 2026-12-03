package de.solvex.store.funktionen.katalog

import de.solvex.store.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class StoreCatalogTest {
    private val self = "de.solvex.store"
    @Test fun excludesEverySelfReleaseButKeepsOtherApps() {
        val other = AppModel(packageName = "other", appName = "Solvex Tools")
        val apps = listOf(AppModel(packageName = self, versionCode = 1), other, AppModel(packageName = self, versionCode = 2))
        assertEquals(listOf(other), apps.withoutStoreApp(self))
    }
    @Test fun selectsOnlyNewestDownloadableSelfRelease() {
        val newest = AppModel(packageName = self, versionCode = 30, apkUrl = "new")
        val apps = listOf(newest, AppModel(packageName = self, versionCode = 20, apkUrl = "old"),
            AppModel(packageName = "other", versionCode = 100, apkUrl = "other"),
            AppModel(packageName = self, versionCode = 40))
        assertEquals(newest, apps.latestStoreApp(self))
        assertNull(listOf(AppModel(packageName = "other")).latestStoreApp(self))
    }
}
