package com.example.appnevera

import android.content.Context
import com.example.appnevera.ui.AlmacenPreferencias

/** Preferencias de la app (tema, nombre del hogar) en SharedPreferences privadas, sin backup. */
class AlmacenPreferenciasAndroid(context: Context) : AlmacenPreferencias {
    private val prefs = context.applicationContext.getSharedPreferences("preferencias", Context.MODE_PRIVATE)
    override fun leer(clave: String): String? = prefs.getString(clave, null)
    override fun guardar(clave: String, valor: String) {
        prefs.edit().putString(clave, valor).apply()
    }
}
