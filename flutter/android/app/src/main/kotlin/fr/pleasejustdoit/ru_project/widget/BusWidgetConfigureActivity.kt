package fr.pleasejustdoit.ru_project.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.TextView
import fr.pleasejustdoit.ru_project.R
import java.text.Normalizer
import java.util.concurrent.Executors

/**
 * Choix de l'arrêt d'un widget bus : à la pose du widget, et en touchant son
 * en-tête ensuite. Recherche insensible aux accents parmi tous les arrêts Ginko.
 */
class BusWidgetConfigureActivity : Activity() {
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var arrets: List<String> = listOf(WidgetApi.DEFAULT_ARRET)
    private lateinit var adapter: ArrayAdapter<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Par défaut « annulé » : si l'utilisateur quitte, le widget n'est pas ajouté
        setResult(RESULT_CANCELED)
        widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }

        actionBar?.hide() // le titre est dans la page
        setContentView(R.layout.activity_bus_configure)
        val search = findViewById<EditText>(R.id.configure_search)
        val list = findViewById<ListView>(R.id.configure_list)
        val progress = findViewById<ProgressBar>(R.id.configure_progress)
        val current = WidgetApi.arret(this, widgetId)
        findViewById<TextView>(R.id.configure_current).text = "Arrêt actuel : $current"

        adapter = ArrayAdapter(this, R.layout.widget_configure_item, R.id.configure_item_text, mutableListOf(current))
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ -> choose(adapter.getItem(position) ?: return@setOnItemClickListener) }

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) = filter(s?.toString().orEmpty())
        })

        progress.visibility = View.VISIBLE
        Executors.newSingleThreadExecutor().execute {
            val loaded = try { WidgetApi.fetchArrets(this) } catch (e: Exception) { emptyList() }
            Handler(Looper.getMainLooper()).post {
                progress.visibility = View.GONE
                if (loaded.isNotEmpty()) arrets = loaded
                else findViewById<TextView>(R.id.configure_current).text =
                    "Liste des arrêts indisponible (hors ligne ?). Arrêt actuel : $current"
                filter(search.text.toString())
            }
        }
    }

    private fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()

    private fun filter(query: String) {
        val q = normalize(query.trim())
        // L'arrêt par défaut en tête quand aucune recherche n'est saisie
        val base = if (q.isEmpty()) listOf(WidgetApi.DEFAULT_ARRET) + arrets.filter { it != WidgetApi.DEFAULT_ARRET } else arrets
        val result = if (q.isEmpty()) base else base.filter { normalize(it).contains(q) }
        adapter.clear()
        adapter.addAll(result)
    }

    private fun choose(arret: String) {
        WidgetApi.setArret(this, widgetId, arret)
        val manager = AppWidgetManager.getInstance(this)
        BusWidgetProvider.refresh(this, manager, intArrayOf(widgetId), null)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }
}
