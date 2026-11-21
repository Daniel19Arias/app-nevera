package com.example.appnevera.domain.compra

import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.ItemCompra
import com.example.appnevera.domain.model.Retirada
import com.example.appnevera.domain.model.claveUbicacion
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/** Producto que consumes a menudo y ya no tienes: candidato a la lista de la compra. */
data class Sugerencia(
    val nombre: String,
    /** Veces que lo has consumido en la ventana analizada. */
    val veces: Int,
    val ultimaVez: LocalDate,
)

const val VENTANA_SUGERENCIAS_DIAS = 90
const val MIN_CONSUMOS_SUGERENCIA = 2

/**
 * Productos consumidos al menos [MIN_CONSUMOS_SUGERENCIA] veces en los últimos
 * [VENTANA_SUGERENCIAS_DIAS] días que no están en la nevera ni ya en la lista.
 * Lo tirado no cuenta: no es señal de que lo quieras. Más frecuentes primero.
 */
fun sugerenciasDeCompra(
    retiradas: List<Retirada>,
    alimentos: List<Alimento>,
    compra: List<ItemCompra>,
    hoy: LocalDate,
): List<Sugerencia> {
    val enStock = alimentos.map { claveUbicacion(it.nombre) }.toSet()
    val enLista = compra.map { claveUbicacion(it.nombre) }.toSet()
    return retiradas
        .filter { it.consumida && it.fecha.daysUntil(hoy) in 0..VENTANA_SUGERENCIAS_DIAS }
        .groupBy { claveUbicacion(it.nombre) }
        .filterKeys { it.isNotBlank() && it !in enStock && it !in enLista }
        .map { (_, filas) ->
            val ultima = filas.maxBy { it.fecha }
            Sugerencia(ultima.nombre, filas.size, ultima.fecha)
        }
        .filter { it.veces >= MIN_CONSUMOS_SUGERENCIA }
        .sortedWith(compareByDescending<Sugerencia> { it.veces }.thenByDescending { it.ultimaVez })
}
