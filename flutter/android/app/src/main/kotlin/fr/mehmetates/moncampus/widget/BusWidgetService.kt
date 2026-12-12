package fr.pleasejustdoit.ru_project.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import org.json.JSONObject

class BusWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        BusRowsFactory(applicationContext, intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0))
}

private class BusRowsFactory(private val context: Context, private val widgetId: Int) :
    RemoteViewsService.RemoteViewsFactory {
    private var rows: List<WidgetRow> = emptyList()

    override fun onCreate() {}
    override fun onDestroy() {}

    override fun onDataSetChanged() {
        val prefs = WidgetApi.widgetPrefs(context)
        // N'affiche que les horaires de l'arrêt actuellement choisi
        val sameStop = prefs.getString("bus_${widgetId}_for", null) == WidgetApi.arret(context, widgetId)
        val cached = if (sameStop) prefs.getString("bus_$widgetId", null) else null
        rows = try {
            BusRows.rows(cached?.let { JSONObject(it) }, prefs.getLong("bus_${widgetId}_time", System.currentTimeMillis()))
        } catch (e: Exception) { emptyList() }
    }

    override fun getCount() = rows.size
    override fun getViewAt(position: Int): RemoteViews = rowView(context, rows[position])
    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount() = 2
    override fun getItemId(position: Int) = position.toLong()
    override fun hasStableIds() = false
}
