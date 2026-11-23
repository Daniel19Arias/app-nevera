package com.example.appnevera.domain.gastos

import com.example.appnevera.domain.model.LineaCompra
import com.example.appnevera.domain.ticket.ParserTicket
import kotlin.math.roundToInt

/** Lo gastado en una categoría de producto durante un mes. */
data class GastoCategoria(
    val nombre: String,
    val importe: Double,
    /** Porcentaje (0..100) sobre el total de las líneas de ese mes. */
    val porcentaje: Int,
)

const val CATEGORIA_SIN_CLASIFICAR = "Otros"

/**
 * Reparte lo gastado en [mes] (1..12) de [anio] por categoría de producto, según las líneas de los
 * tickets. Lo que no se reconoce va a "Otros". De mayor a menor gasto. Solo cuenta las líneas con
 * importe, así que puede quedar por debajo del total del mes (hay tickets guardados sin líneas).
 */
fun gastoPorCategoria(lineas: List<LineaCompra>, anio: Int, mes: Int): List<GastoCategoria> {
    val delMes = lineas.filter { it.fecha.year == anio && it.fecha.month.ordinal + 1 == mes && it.importe > 0.0 }
    val total = delMes.sumOf { it.importe }
    if (total <= 0.0) return emptyList()
    return delMes
        .groupBy { ParserTicket.categoriaDe(it.nombre)?.etiqueta ?: CATEGORIA_SIN_CLASIFICAR }
        .map { (nombre, l) ->
            val importe = l.sumOf { it.importe }
            GastoCategoria(nombre, importe, (importe * 100 / total).roundToInt())
        }
        .sortedByDescending { it.importe }
}
