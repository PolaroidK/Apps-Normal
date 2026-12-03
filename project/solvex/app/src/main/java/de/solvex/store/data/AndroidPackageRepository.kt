package de.solvex.store.data

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import de.solvex.store.domain.repository.PackageRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidPackageRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : PackageRepository {

    private val packageManager: PackageManager = context.packageManager

    override fun isAppInstalled(packageName: String): Boolean {
        return try {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    override fun getInstalledVersionCode(packageName: String): Long {
        return try {
            val info = packageManager.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(0),
            )
            val code = info.longVersionCode
            Log.d("Solvex", "Gefundener VersionCode für $packageName: $code")
            code
        } catch (e: PackageManager.NameNotFoundException) {
            -1L
        }
    }

    override fun getInstalledVersionName(packageName: String): String? {
        return try {
            val info = packageManager.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(0),
            )
            info.versionName
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
    }

    override fun launchApp(packageName: String): Boolean {
        return try {
            val intent = packageManager.getLaunchIntentForPackage(packageName)
            if (intent != null) {
                context.startActivity(intent)
                true
            } else {
                false
            }
        } catch (e: Exception) {
            false
        }
    }
}
