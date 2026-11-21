package com.example.appnevera.domain.gastos

import com.example.appnevera.domain.model.LineaCompra
import com.example.appnevera.domain.model.claveUbicacion
import kotlin.math.roundToInt
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/** Un producto cuyo precio por unidad subió entre sus dos últimas compras. */
data class SubidaPrecio(
    val nombre: String,
    val anterior: Double,
    val actual: Double,
    val fecha: LocalDate,
) {
    /** Subida en porcentaje, redondeada. */
    val porcentaje: Int get() = ((actual / anterior - 1) * 100).roundToInt()
}

const val UMBRAL_SUBIDA_PRECIO = 0.10
const val VENTANA_SUBIDA_DIAS = 60

/**
 * Productos cuyo precio por unidad de la última compra supera en al menos
 * [UMBRAL_SUBIDA_PRECIO] al de la compra anterior, si la última fue en los
 * últimos [VENTANA_SUBIDA_DIAS] días. Compras del mismo día se promedian.
 * Mayor subida primero.
 */
fun subidasDePrecio(lineas: List<LineaCompra>, hoy: LocalDate): List<SubidaPrecio> =
    lineas
        .filter { it.unidades > 0 && it.importe > 0.0 }
        .groupBy { claveUbicacion(it.nombre) }
        .filterKeys { it.isNotBlank() }
        .mapNotNull { (_, filas) ->
            val porDia = filas.groupBy { it.fecha }
                .map { (dia, l) -> dia to l.sumOf { it.importe } / l.sumOf { it.unidades } }
                .sortedBy { it.first }
            if (porDia.size < 2) return@mapNotNull null
            val (ultimo, actual) = porDia.last()
            val anterior = porDia[porDia.size - 2].second
            if (ultimo.daysUntil(hoy) !in 0..VENTANA_SUBIDA_DIAS) return@mapNotNull null
            if (actual < anterior * (1 + UMBRAL_SUBIDA_PRECIO)) return@mapNotNull null
            SubidaPrecio(filas.last { it.fecha == ultimo }.nombre, anterior, actual, ultimo)
        }
        .sortedByDescending { it.actual / it.anterior }
