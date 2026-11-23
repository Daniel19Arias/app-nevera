package com.example.appnevera

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

private const val PREFS = "widget_caducidad"
private const val CLAVE_LINEAS = "lineas"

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

/** Guarda el resumen y refresca los widgets colocados. */
fun actualizarWidgetCaducidad(context: Context, resumen: String) {
    val app = context.applicationContext
    app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(CLAVE_LINEAS, resumen).apply()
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
