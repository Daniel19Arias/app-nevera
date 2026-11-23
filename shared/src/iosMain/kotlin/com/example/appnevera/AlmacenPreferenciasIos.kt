package com.example.appnevera

import com.example.appnevera.ui.AlmacenPreferencias
import platform.Foundation.NSUserDefaults

/** Preferencias de la app en NSUserDefaults. */
class AlmacenPreferenciasIos : AlmacenPreferencias {
    private val d = NSUserDefaults.standardUserDefaults
    override fun leer(clave: String): String? = d.stringForKey("pref.$clave")
    override fun guardar(clave: String, valor: String) = d.setObject(valor, "pref.$clave")
}
