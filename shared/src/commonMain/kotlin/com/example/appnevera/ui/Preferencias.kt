package com.example.appnevera.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Dónde se guardan las preferencias de la app en este móvil (cada plataforma aporta la suya). */
interface AlmacenPreferencias {
    fun leer(clave: String): String?
    fun guardar(clave: String, valor: String)
}

/** Sin persistencia: las preferencias se pierden al cerrar la app. */
class AlmacenPreferenciasEnMemoria : AlmacenPreferencias {
    private val datos = mutableMapOf<String, String>()
    override fun leer(clave: String) = datos[clave]
    override fun guardar(clave: String, valor: String) { datos[clave] = valor }
}

enum class ModoTema(val etiqueta: String) {
    SISTEMA("Sistema"),
    CLARO("Claro"),
    OSCURO("Oscuro"),
}

/** Preferencias de este móvil observables desde la interfaz: tema y nombre del hogar. */
class Preferencias(private val almacen: AlmacenPreferencias) {

    var modoTema: ModoTema by mutableStateOf(
        ModoTema.entries.firstOrNull { it.name == almacen.leer(CLAVE_TEMA) } ?: ModoTema.SISTEMA,
    )
        private set

    var nombreHogar: String by mutableStateOf(almacen.leer(CLAVE_HOGAR).orEmpty())
        private set

    fun cambiarTema(modo: ModoTema) {
        modoTema = modo
        almacen.guardar(CLAVE_TEMA, modo.name)
    }

    fun cambiarNombreHogar(nombre: String) {
        val limpio = nombre.trim().take(30)
        nombreHogar = limpio
        almacen.guardar(CLAVE_HOGAR, limpio)
    }

    private companion object {
        const val CLAVE_TEMA = "tema"
        const val CLAVE_HOGAR = "hogar"
    }
}

/** Saludo de la pantalla de inicio: "Hola" o "Hola, <hogar>". */
fun saludo(nombreHogar: String): String = if (nombreHogar.isBlank()) "Hola" else "Hola, ${nombreHogar.trim()}"
