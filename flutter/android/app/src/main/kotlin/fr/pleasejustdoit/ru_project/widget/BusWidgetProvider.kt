package fr.pleasejustdoit.ru_project.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import fr.pleasejustdoit.ru_project.MainActivity
import fr.pleasejustdoit.ru_project.R
import org.json.JSONObject
import java.util.Calendar
import java.util.concurrent.Executors

/**
 * Widget « Bus » : prochains passages à un arrêt Ginko choisi pour CE widget
 * (plusieurs widgets = plusieurs arrêts). Redimensionnable librement.
 */
class BusWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refresh(context, manager, ids, goAsync())
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                refresh(context, AppWidgetManager.getInstance(context), intArrayOf(id), goAsync())
            }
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
        const val ACTION_REFRESH = "fr.pleasejustdoit.ru_project.BUS_WIDGET_REFRESH"
        private val executor = Executors.newSingleThreadExecutor()

        fun refresh(context: Context, manager: AppWidgetManager, ids: IntArray, pending: PendingResult?) {
            if (ids.isEmpty()) { pending?.finish(); return }
            ids.forEach { manager.updateAppWidget(it, buildViews(context, it, loading = true)) }
            executor.execute {
                try {
                    ids.forEach { id ->
                        val arret = WidgetApi.arret(context, id)
                        val json = try { WidgetApi.fetchHoraires(context, arret).toString() } catch (e: Exception) { null }
                        val prefs = WidgetApi.widgetPrefs(context).edit()
                        if (json != null) {
                            prefs.putString("bus_$id", json)
                                .putLong("bus_${id}_time", System.currentTimeMillis())
                                .putString("bus_${id}_for", arret)
                        }
                        prefs.putBoolean("bus_${id}_error", json == null).commit()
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
            val arret = WidgetApi.arret(context, widgetId)
            val views = RemoteViews(context.packageName, R.layout.widget_menu)
            views.setTextViewText(R.id.widget_title, arret)
            views.setImageViewResource(R.id.widget_icon, R.drawable.ic_widget_bus)

            val at = prefs.getLong("bus_${widgetId}_time", 0L)
            val error = prefs.getBoolean("bus_${widgetId}_error", false)
            val hhmm = if (at > 0) android.text.format.DateFormat.format("HH:mm", at).toString() else null
            views.setTextViewText(R.id.widget_subtitle, when {
                loading && hhmm == null -> "Chargement…"
                error && hhmm != null -> "Hors ligne · màj $hhmm"
                error -> "Pas de passage trouvé"
                hhmm != null -> "Prochains passages · màj $hhmm"
                else -> ""
            })

            val serviceIntent = Intent(context, BusWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            views.setRemoteAdapter(R.id.widget_list, serviceIntent)
            views.setEmptyView(R.id.widget_list, R.id.widget_empty)
            views.setTextViewText(
                R.id.widget_empty,
                if (loading) "Chargement…" else "Aucun passage pour le moment. Touchez ↻ pour réessayer.",
            )

            // En-tête : changer d'arrêt ; liste : ouvrir l'app ; ↻ : rafraîchir CE widget
            val configure = PendingIntent.getActivity(
                context, widgetId,
                Intent(context, BusWidgetConfigureActivity::class.java)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    .setData(Uri.parse("ruwidget://bus/$widgetId")),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_header, configure)
            views.setPendingIntentTemplate(R.id.widget_list, PendingIntent.getActivity(
                context, 1, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            ))
            val refresh = PendingIntent.getBroadcast(
                context, widgetId,
                Intent(context, BusWidgetProvider::class.java)
                    .setAction(ACTION_REFRESH)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_refresh, refresh)
            WidgetApi.applySize(context, views, AppWidgetManager.getInstance(context), widgetId, loading)
            return views
        }
    }
}

/** Lignes du widget bus : une par ligne + destination, avec les heures de passage. */
object BusRows {
    fun rows(json: JSONObject?, fetchedAt: Long): List<WidgetRow> {
        val lignes = json?.optJSONObject("lignes") ?: return emptyList()
        val from = Calendar.getInstance().apply { timeInMillis = fetchedAt }
        val rows = mutableListOf<WidgetRow>()
        for (ligne in lignes.keys()) {
            val destinations = lignes.getJSONObject(ligne)
            for (destination in destinations.keys()) {
                val temps = destinations.getJSONArray(destination)
                val heures = (0 until temps.length()).joinToString("   ") { WidgetApi.heurePassage(temps.getString(it), from) }
                rows.add(WidgetRow(WidgetRow.ITEM, "$ligne → $destination", heures))
            }
        }
        return rows
    }
}
