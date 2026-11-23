package com.example.appnevera.domain.compra

import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.ItemCompra
import com.example.appnevera.domain.model.Retirada
import com.example.appnevera.domain.model.claveUbicacion
import com.example.appnevera.domain.model.mismoNucleoDeNombre
import com.example.appnevera.domain.model.nucleoDeNombre
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/** Producto que consumes a menudo y ya no tienes: candidato a la lista de la compra. */
data class Sugerencia(
    val nombre: String,
    /** Veces que lo has consumido en la ventana analizada. */
    val veces: Int,
    val ultimaVez: LocalDate,
    /** Es un básico de casa que ahora no tienes (no sale de la frecuencia de consumo). */
    val basico: Boolean = false,
)

const val VENTANA_SUGERENCIAS_DIAS = 90
const val MIN_CONSUMOS_SUGERENCIA = 2

/**
 * Productos consumidos al menos [MIN_CONSUMOS_SUGERENCIA] veces en los últimos
 * [VENTANA_SUGERENCIAS_DIAS] días que no están en la nevera ni ya en la lista.
 * Lo tirado no cuenta: no es señal de que lo quieras. Más frecuentes primero.
 * Antes van los [basicos] de casa que no tienes ni tienes ya apuntados en la lista.
 */
fun sugerenciasDeCompra(
    retiradas: List<Retirada>,
    alimentos: List<Alimento>,
    compra: List<ItemCompra>,
    hoy: LocalDate,
    basicos: List<String> = emptyList(),
): List<Sugerencia> {
    val enStock = alimentos.map { claveUbicacion(it.nombre) }.toSet()
    val enLista = compra.map { claveUbicacion(it.nombre) }.toSet()
    val frecuentes = retiradas
        .filter { it.consumida && it.fecha.daysUntil(hoy) in 0..VENTANA_SUGERENCIAS_DIAS }
        .groupBy { claveUbicacion(it.nombre) }
        .filterKeys { it.isNotBlank() && it !in enStock && it !in enLista }
        .map { (_, filas) ->
            val ultima = filas.maxBy { it.fecha }
            Sugerencia(ultima.nombre, filas.size, ultima.fecha)
        }
        .filter { it.veces >= MIN_CONSUMOS_SUGERENCIA }
        .sortedWith(compareByDescending<Sugerencia> { it.veces }.thenByDescending { it.ultimaVez })

    // Un básico se considera presente si hay algo con su mismo núcleo ("Leche" y "Leche entera"), en la nevera o en la lista
    fun hayDe(nombre: String, nombres: List<String>): Boolean {
        val n = nucleoDeNombre(nombre) ?: return true
        return nombres.any { otro -> nucleoDeNombre(otro)?.let { mismoNucleoDeNombre(it, n) } == true }
    }
    val delStock = alimentos.map { it.nombre }
    val delLista = compra.map { it.nombre }
    val faltanBasicos = basicos
        .filter { it.isNotBlank() && !hayDe(it, delStock) && !hayDe(it, delLista) }
        .distinctBy { claveUbicacion(it) }
        .map { Sugerencia(it, veces = 0, ultimaVez = hoy, basico = true) }
    val clavesBasicas = faltanBasicos.map { claveUbicacion(it.nombre) }.toSet()
    return faltanBasicos + frecuentes.filter { claveUbicacion(it.nombre) !in clavesBasicas }
}
