package de.solvex.plansync.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import de.solvex.plansync.MainActivity
import de.solvex.plansync.R

class PlanSyncWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { appWidgetId ->
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        private const val PREFS = "plansync_widget_snapshot"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, PlanSyncWidgetProvider::class.java)
            manager.getAppWidgetIds(component).forEach { widgetId ->
                updateWidget(context, manager, widgetId)
            }
        }

        private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val title = prefs.getString("title", "PlanSync") ?: "PlanSync"
            val shiftType = prefs.getString("shiftType", "App öffnen") ?: "App öffnen"
            val shiftDate = prefs.getString("shiftDate", "") ?: ""
            val shiftTime = prefs.getString("shiftTime", "") ?: ""
            val company = prefs.getString("company", "Dienstplan") ?: "Dienstplan"
            val homeOffice = prefs.getBoolean("homeOffice", false)

            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val views = RemoteViews(context.packageName, R.layout.widget_plansync).apply {
                setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                setTextViewText(R.id.widget_title, title)
                setTextViewText(R.id.widget_shift_type, shiftType)
                setTextViewText(R.id.widget_time, listOf(shiftDate, shiftTime).filter { it.isNotBlank() }.joinToString(" · "))
                setTextViewText(R.id.widget_company, company)
                setViewVisibility(R.id.widget_homeoffice, if (homeOffice) View.VISIBLE else View.GONE)
            }

            manager.updateAppWidget(widgetId, views)
        }
    }
}
