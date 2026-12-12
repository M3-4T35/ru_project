package fr.pleasejustdoit.ru_project.widget

import android.content.Context
import android.content.SharedPreferences
import android.appwidget.AppWidgetManager
import android.view.View
import android.widget.RemoteViews
import fr.pleasejustdoit.ru_project.R
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Accès réseau et stockage partagés par les widgets de l'écran d'accueil.
 * Les widgets interrogent l'API eux-mêmes : ils fonctionnent app fermée.
 */
object WidgetApi {
    /** Préférences écrites par l'app Flutter via le paquet home_widget. */
    private const val FLUTTER_PREFS = "HomeWidgetPreferences"

    /** Préférences propres aux widgets (cache JSON, arrêt de chaque widget bus). */
    private const val WIDGET_PREFS = "RuWidgetPreferences"

    const val DEFAULT_SERVER_URL = "https://ru.mehmetates.fr"
    const val DEFAULT_RESTAURANT_ID = "r135"
    const val DEFAULT_RESTAURANT_NAME = "RU Lumière"
    const val DEFAULT_ARRET = "Crous Université"

    fun flutterPrefs(context: Context): SharedPreferences =
        context.getSharedPreferences(FLUTTER_PREFS, Context.MODE_PRIVATE)

    fun widgetPrefs(context: Context): SharedPreferences =
        context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)

    private fun apiBase(context: Context): String {
        val server = flutterPrefs(context).getString("serverUrl", null)?.trimEnd('/')
            ?: DEFAULT_SERVER_URL
        return "$server/api"
    }

    fun restaurantId(context: Context): String =
        flutterPrefs(context).getString("restaurantId", null) ?: DEFAULT_RESTAURANT_ID

    fun restaurantName(context: Context): String =
        flutterPrefs(context).getString("restaurantName", null) ?: DEFAULT_RESTAURANT_NAME

    fun arret(context: Context, widgetId: Int): String =
        widgetPrefs(context).getString("arret_$widgetId", null) ?: DEFAULT_ARRET

    fun setArret(context: Context, widgetId: Int, arret: String) {
        widgetPrefs(context).edit().putString("arret_$widgetId", arret).apply()
    }

    fun forgetWidget(context: Context, widgetId: Int) {
        widgetPrefs(context).edit()
            .remove("arret_$widgetId")
            .remove("menu_$widgetId")
            .remove("bus_$widgetId")
            .apply()
    }

    /** GET JSON ; lève une exception en cas d'échec réseau ou HTTP. */
    private fun getJson(url: String): JSONObject {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 8000
        connection.readTimeout = 8000
        connection.setRequestProperty("Accept", "application/json")
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    fun fetchMenus(context: Context): JSONObject =
        getJson("${apiBase(context)}/ru/menus?restaurantId=${encode(restaurantId(context))}")

    fun fetchHoraires(context: Context, arret: String): JSONObject =
        getJson("${apiBase(context)}/ginko/info?lieu=${encode(arret)}")

    fun fetchArrets(context: Context): List<String> {
        val array = getJson("${apiBase(context)}/ginko/arrets").getJSONArray("arrets")
        return List(array.length()) { array.getString(it) }
    }

    fun now(): String = SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date())

    /**
     * « 7 min » -> heure de passage (« 10:49 ») calculée à la récupération :
     * contrairement à un délai, elle reste juste même si le widget n'est pas
     * rafraîchi tout de suite. Les autres formats sont gardés tels quels.
     */
    fun heurePassage(temps: String, from: Calendar = Calendar.getInstance()): String {
        val minutes = Regex("""^\s*(\d+)\s*min""", RegexOption.IGNORE_CASE).find(temps)
            ?.groupValues?.get(1)?.toIntOrNull()
            ?: return temps.trim()
        val passage = (from.clone() as Calendar).apply { add(Calendar.MINUTE, minutes) }
        return SimpleDateFormat("HH:mm", Locale.FRANCE).format(passage.time)
    }

    /** « 2026-12-14 » -> « Aujourd'hui », « Demain » ou « Lundi 14 décembre ». */
    fun libelleJour(isoDate: String): String {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.FRANCE).parse(isoDate) ?: return isoDate
        val day = Calendar.getInstance().apply { time = parsed }
        val today = Calendar.getInstance()
        fun sameDay(a: Calendar, b: Calendar) =
            a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
        if (sameDay(day, today)) return "Aujourd'hui"
        val tomorrow = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        if (sameDay(day, tomorrow)) return "Demain"
        return SimpleDateFormat("EEEE d MMMM", Locale.FRANCE).format(parsed)
            .replaceFirstChar { it.titlecase(Locale.FRANCE) }
    }

    /**
     * Adapte l'en-tête à la largeur réelle du widget (redimensionnement libre) :
     * icône masquée sous 150 dp, bouton ↻ sous 100 dp, marges réduites.
     */
    fun applySize(context: Context, views: RemoteViews, manager: AppWidgetManager, widgetId: Int, loading: Boolean) {
        val width = manager.getAppWidgetOptions(widgetId).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
        val tiny = width < 100
        views.setViewVisibility(R.id.widget_icon, if (width < 150) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.widget_refresh_box, if (tiny) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.widget_progress, if (loading && !tiny) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.widget_refresh, if (loading) View.GONE else View.VISIBLE)
        val padding = (context.resources.displayMetrics.density * if (width < 150) 8 else 12).toInt()
        views.setViewPadding(R.id.widget_root, padding, padding, padding, padding)
    }
}
