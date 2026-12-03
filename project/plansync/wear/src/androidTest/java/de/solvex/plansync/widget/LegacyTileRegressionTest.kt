package de.solvex.plansync.widget

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.wear.protolayout.DeviceParametersBuilders
import androidx.wear.tiles.RequestBuilders
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneId

/** Derselbe Verhaltenstest kann gegen die ursprüngliche und die korrigierte APK laufen. */
@RunWith(AndroidJUnit4::class)
class LegacyTileRegressionTest {
    @Test fun expiredLegacySnapshotIsNotRendered() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("wear_plan_snapshot", Context.MODE_PRIVATE)
        val now = Instant.now()
        prefs.edit().clear().putString("uid", "synthetisches-konto")
            .putString("myTodayUserId", "synthetisches-konto").putString("myTodayType", "CUSTOM")
            .putString("myTodayCustomLabel", "AbgelaufeneTestschicht")
            .putLong("myTodayStart", now.epochSecond - 3600).putLong("myTodayEnd", now.epochSecond - 60).commit()
        try {
            val request = RequestBuilders.TileRequest.Builder().setDeviceConfiguration(
                DeviceParametersBuilders.DeviceParameters.Builder().setScreenWidthDp(225).setScreenHeightDp(225)
                    .setScreenDensity(2f).setFontScale(1f).build()
            ).build()
            val method = Class.forName("de.solvex.plansync.tile.MainTileServiceKt").declaredMethods
                .first { it.name == "tile" && it.parameterCount in listOf(2, 4) }
                .apply { isAccessible = true }
            val result = if (method.parameterCount == 2) method.invoke(null, request, context)
                else method.invoke(null, request, context, now, ZoneId.systemDefault())
            val proto = result.javaClass.getMethod("toProto").invoke(result)
            val text = (proto.javaClass.getMethod("toByteArray").invoke(proto) as ByteArray).toString(Charsets.UTF_8)
            assertFalse("Eine abgelaufene Schicht bleibt im tatsächlich erzeugten Tile sichtbar.", text.contains("AbgelaufeneTestschicht"))
        } finally {
            prefs.edit().clear().commit()
        }
    }
}
