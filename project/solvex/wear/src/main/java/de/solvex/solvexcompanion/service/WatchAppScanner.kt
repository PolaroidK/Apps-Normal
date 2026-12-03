package de.solvex.solvexcompanion.service

import android.content.Context
import android.content.pm.PackageManager
import org.json.JSONArray
import org.json.JSONObject

object WatchAppScanner {
    fun getInstalledAppsJson(context: Context): String {
        val pm = context.packageManager
        val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
        val jsonArray = JSONArray()

        for (app in apps) {
            // Wir filtern nach unseren eigenen Apps oder Apps, die im Launcher auftauchen
            // Da wir nur "relevante" Apps wollen, prüfen wir auf den Launcher Intent
            val launchIntent = pm.getLaunchIntentForPackage(app.packageName)
            if (launchIntent != null) {
                try {
                    val packageInfo = pm.getPackageInfo(
                        app.packageName,
                        PackageManager.PackageInfoFlags.of(0L),
                    )

                    val versionCode = packageInfo.longVersionCode

                    val appObj = JSONObject()
                    appObj.put("packageName", app.packageName)
                    appObj.put("versionName", packageInfo.versionName ?: "0.0")
                    appObj.put("versionCode", versionCode)
                    
                    jsonArray.put(appObj)
                } catch (_: Exception) { }
            }
        }
        return jsonArray.toString()
    }
}
