package de.solvex.store.domain.repository

interface PackageRepository {
    fun isAppInstalled(packageName: String): Boolean
    fun getInstalledVersionCode(packageName: String): Long
    fun getInstalledVersionName(packageName: String): String?
    fun launchApp(packageName: String): Boolean
}
