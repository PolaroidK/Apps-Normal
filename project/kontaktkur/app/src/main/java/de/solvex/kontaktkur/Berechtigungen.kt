package de.solvex.kontaktkur

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** Laufzeitberechtigungen der App an einer Stelle. */
object Berechtigungen {
    /** Ohne sie kann die App nicht arbeiten: Kontakte lesen und schreiben, ab Android 17 das lokale Netz. */
    fun noetig(): List<String> = buildList {
        add(Manifest.permission.READ_CONTACTS)
        add(Manifest.permission.WRITE_CONTACTS)
        if (Build.VERSION.SDK_INT >= ANDROID_17) add(Manifest.permission.ACCESS_LOCAL_NETWORK)
    }

    /** Alles, was die App erfragt; die Benachrichtigung zur laufenden Verbindung ist erwünscht, aber nicht nötig. */
    fun anzufragen(): List<String> = noetig() + Manifest.permission.POST_NOTIFICATIONS

    fun vollstaendig(context: Context): Boolean =
        noetig().all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    private const val ANDROID_17 = 37
}
