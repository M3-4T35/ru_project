package fr.pleasejustdoit.ru_project.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import fr.pleasejustdoit.ru_project.R
import org.json.JSONObject

/** Une ligne de la liste d'un widget. */
data class WidgetRow(val type: Int, val title: String, val text: String = "", val muted: Boolean = false) {
    companion object {
        const val HEADER = 0
        const val ITEM = 1
    }
}

/** Transforme la réponse /ru/menus en lignes : repas, puis sections et plats. */
object MenuRows {
    /** Premier jour renvoyé par l'API (elle ne renvoie que les jours à venir). */
    fun firstMenu(json: JSONObject): JSONObject? {
        val menus = json.optJSONArray("menus") ?: return null
        return if (menus.length() > 0) menus.getJSONObject(0) else null
    }

    fun rows(json: JSONObject?): List<WidgetRow> {
        val menu = json?.let { firstMenu(it) } ?: return emptyList()
        if (menu.has("fermeture")) {
            return listOf(WidgetRow(WidgetRow.ITEM, "Fermé", menu.optString("fermeture")))
        }
        val rows = mutableListOf<WidgetRow>()
        val repas = menu.optJSONArray("repas") ?: return rows
        for (i in 0 until repas.length()) {
            val r = repas.getJSONObject(i)
            val nom = r.optString("nom")
            if (nom.isNotEmpty()) rows.add(WidgetRow(WidgetRow.HEADER, nom))
            val sections = r.optJSONArray("sections") ?: continue
            for (j in 0 until sections.length()) {
                val s = sections.getJSONObject(j)
                val plats = s.optJSONArray("plats")
                if (plats == null || plats.length() == 0) {
                    rows.add(WidgetRow(WidgetRow.ITEM, s.optString("titre"), "Menu non communiqué", muted = true))
                } else {
                    val text = (0 until plats.length()).joinToString("\n") { "• " + plats.getString(it) }
                    rows.add(WidgetRow(WidgetRow.ITEM, s.optString("titre"), text))
                }
            }
        }
        return rows
    }
}

class MenuWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        MenuRowsFactory(applicationContext, intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0))
}

private class MenuRowsFactory(private val context: Context, private val widgetId: Int) :
    RemoteViewsService.RemoteViewsFactory {
    private var rows: List<WidgetRow> = emptyList()

    override fun onCreate() {}
    override fun onDestroy() {}

    // Lit le menu mis en cache par MenuWidgetProvider (pas de réseau ici)
    override fun onDataSetChanged() {
        val cached = WidgetApi.widgetPrefs(context).getString("menu_$widgetId", null)
        rows = try { MenuRows.rows(cached?.let { JSONObject(it) }) } catch (e: Exception) { emptyList() }
    }

    override fun getCount() = rows.size
    override fun getViewAt(position: Int): RemoteViews = rowView(context, rows[position])
    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount() = 2
    override fun getItemId(position: Int) = position.toLong()
    override fun hasStableIds() = false
}

/** Vue d'une ligne, commune aux deux widgets. */
fun rowView(context: Context, row: WidgetRow): RemoteViews {
    if (row.type == WidgetRow.HEADER) {
        return RemoteViews(context.packageName, R.layout.widget_row_header).apply {
            setTextViewText(R.id.row_title, row.title)
        }
    }
    return RemoteViews(context.packageName, R.layout.widget_row_item).apply {
        setTextViewText(R.id.row_title, row.title)
        setTextViewText(R.id.row_text, row.text)
        setViewVisibility(R.id.row_text, if (row.text.isEmpty()) View.GONE else View.VISIBLE)
        setTextColor(R.id.row_text, context.getColor(if (row.muted) R.color.widget_text_muted else R.color.widget_text))
        // Toucher une ligne ouvre l'app (modèle défini par le provider)
        setOnClickFillInIntent(R.id.row_root, Intent())
    }
}
