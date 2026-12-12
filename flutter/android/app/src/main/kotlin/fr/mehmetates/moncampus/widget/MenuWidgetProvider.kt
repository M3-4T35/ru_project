package fr.pleasejustdoit.ru_project.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import fr.pleasejustdoit.ru_project.MainActivity
import fr.pleasejustdoit.ru_project.R
import org.json.JSONObject
import java.util.concurrent.Executors

/**
 * Widget « Menu du RU » : prochain menu publié, avec tous les repas et
 * toutes les sections. Redimensionnable librement ; la liste défile.
 */
class MenuWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refresh(context, manager, ids, goAsync())
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, MenuWidgetProvider::class.java))
            refresh(context, manager, ids, goAsync())
        }
    }

    // Redimensionnement : redessine sans recharger les données
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) {
        manager.updateAppWidget(id, buildViews(context, id, loading = false))
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        ids.forEach { WidgetApi.forgetWidget(context, it) }
    }

    companion object {
        const val ACTION_REFRESH = "fr.pleasejustdoit.ru_project.MENU_WIDGET_REFRESH"
        private val executor = Executors.newSingleThreadExecutor()

        /** Récupère le menu hors du thread principal puis redessine les widgets. */
        fun refresh(context: Context, manager: AppWidgetManager, ids: IntArray, pending: PendingResult?) {
            if (ids.isEmpty()) { pending?.finish(); return }
            ids.forEach { manager.updateAppWidget(it, buildViews(context, it, loading = true)) }
            executor.execute {
                try {
                    val json = try { WidgetApi.fetchMenus(context).toString() } catch (e: Exception) { null }
                    val prefs = WidgetApi.widgetPrefs(context).edit()
                    ids.forEach { id ->
                        if (json != null) prefs.putString("menu_$id", json).putString("menu_${id}_at", WidgetApi.now())
                        prefs.putBoolean("menu_${id}_error", json == null)
                    }
                    prefs.commit()
                    ids.forEach { id ->
                        manager.updateAppWidget(id, buildViews(context, id, loading = false))
                        manager.notifyAppWidgetViewDataChanged(id, R.id.widget_list)
                    }
                } finally {
                    pending?.finish()
                }
            }
        }

        fun buildViews(context: Context, widgetId: Int, loading: Boolean): RemoteViews {
            val prefs = WidgetApi.widgetPrefs(context)
            val views = RemoteViews(context.packageName, R.layout.widget_menu)
            val cached = prefs.getString("menu_$widgetId", null)

            views.setTextViewText(R.id.widget_title, WidgetApi.restaurantName(context))
            views.setTextViewText(R.id.widget_subtitle, subtitle(context, widgetId, cached, loading))

            // Liste défilante alimentée par MenuWidgetService
            val serviceIntent = Intent(context, MenuWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            views.setRemoteAdapter(R.id.widget_list, serviceIntent)
            views.setEmptyView(R.id.widget_list, R.id.widget_empty)
            views.setTextViewText(
                R.id.widget_empty,
                if (cached == null && !loading) "Menu indisponible. Touchez ↻ pour réessayer." else "Chargement…",
            )

            // Toucher le widget ouvre l'app ; ↻ rafraîchit
            val openApp = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_header, openApp)
            views.setPendingIntentTemplate(R.id.widget_list, PendingIntent.getActivity(
                context, 1, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            ))
            val refresh = PendingIntent.getBroadcast(
                context, 0,
                Intent(context, MenuWidgetProvider::class.java).setAction(ACTION_REFRESH),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_refresh, refresh)
            WidgetApi.applySize(context, views, AppWidgetManager.getInstance(context), widgetId, loading)
            return views
        }

        private fun subtitle(context: Context, widgetId: Int, cached: String?, loading: Boolean): String {
            if (loading && cached == null) return "Chargement…"
            val prefs = WidgetApi.widgetPrefs(context)
            val day = cached?.let { MenuRows.firstMenu(JSONObject(it))?.optString("date") }
                ?.let { WidgetApi.libelleJour(it) } ?: "Pas de menu publié"
            val at = prefs.getString("menu_${widgetId}_at", null)
            val error = prefs.getBoolean("menu_${widgetId}_error", false)
            return when {
                error && at != null -> "$day · hors ligne (màj $at)"
                at != null -> "$day · màj $at"
                else -> day
            }
        }
    }
}
