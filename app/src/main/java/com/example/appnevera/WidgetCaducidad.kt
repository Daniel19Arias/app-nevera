package com.example.appnevera

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.diasRestantes
import kotlinx.datetime.LocalDate

private const val PREFS = "widget_caducidad"
private const val CLAVE_LINEAS = "lineas"
private const val MAX_LINEAS = 4
private const val DIAS_AVISO = 3

/**
 * Widget de la pantalla de inicio con lo que caduca pronto. No consulta la red: la app guarda
 * un resumen cada vez que carga o cambia el inventario y el widget solo lo muestra.
 */
class WidgetCaducidad : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, vistas(context)) }
    }
}

private fun vistas(context: Context): RemoteViews {
    val lineas = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(CLAVE_LINEAS, null)
    val v = RemoteViews(context.packageName, R.layout.widget_caducidad)
    v.setTextViewText(
        R.id.widget_lineas,
        lineas ?: "Abre Frescor para ver lo que caduca.",
    )
    val abrir = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    v.setOnClickPendingIntent(R.id.widget_raiz, abrir)
    return v
}

/** Texto del widget: lo que caduca en [DIAS_AVISO] días o antes, o un mensaje tranquilizador. */
internal fun textoWidget(alimentos: List<Alimento>, hoy: LocalDate): String {
    val proximos = alimentos.filter { it.diasRestantes(hoy) <= DIAS_AVISO }.sortedBy { it.fechaCaducidad }
    if (proximos.isEmpty()) return "Nada caduca en los próximos $DIAS_AVISO días 🎉"
    val lineas = proximos.take(MAX_LINEAS).joinToString("\n") { a ->
        val d = a.diasRestantes(hoy)
        "• ${a.nombre}: " + when {
            d < 0 -> "caducado"
            d == 0 -> "hoy"
            d == 1 -> "mañana"
            else -> "en $d días"
        }
    }
    val resto = proximos.size - MAX_LINEAS
    return if (resto > 0) "$lineas\n+ $resto más" else lineas
}

/** Guarda el resumen y refresca los widgets colocados. */
fun actualizarWidgetCaducidad(context: Context, alimentos: List<Alimento>, hoy: LocalDate) {
    val app = context.applicationContext
    app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(CLAVE_LINEAS, textoWidget(alimentos, hoy)).apply()
    refrescarWidgets(app)
}

/** Al cerrar sesión: borra el resumen para no dejar datos a la vista. */
fun borrarWidgetCaducidad(context: Context) {
    val app = context.applicationContext
    app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(CLAVE_LINEAS).apply()
    refrescarWidgets(app)
}

private fun refrescarWidgets(app: Context) {
    val manager = AppWidgetManager.getInstance(app)
    val ids = manager.getAppWidgetIds(ComponentName(app, WidgetCaducidad::class.java))
    ids.forEach { manager.updateAppWidget(it, vistas(app)) }
}
