package com.example.appnevera.domain.gastos

import com.example.appnevera.domain.model.LineaCompra
import com.example.appnevera.domain.model.Retirada
import com.example.appnevera.domain.model.mismoNucleoDeNombre
import com.example.appnevera.domain.model.nucleoDeNombre
import com.example.appnevera.domain.ticket.ParserTicket
import kotlin.math.roundToInt

/** Unidades consumidas y tiradas en un mes. */
data class ResumenRetiradas(
    val consumidas: Int,
    val tiradas: Int,
) {
    val total: Int get() = consumidas + tiradas

    /** Porcentaje (0..100) de lo retirado que se tiró; null si no hay datos. */
    val porcentajeTirado: Int?
        get() = if (total == 0) null else (tiradas * 100.0 / total).roundToInt()
}

/** Suma las unidades consumidas y tiradas en [mes] (1..12) de [anio]. */
fun List<Retirada>.resumenRetiradasDe(anio: Int, mes: Int): ResumenRetiradas {
    val delMes = filter { it.fecha.year == anio && it.fecha.month.ordinal + 1 == mes }
    return ResumenRetiradas(
        consumidas = delMes.filter { it.consumida }.sumOf { it.unidades },
        tiradas = delMes.filterNot { it.consumida }.sumOf { it.unidades },
    )
}

/**
 * Lo tirado en un mes, en euros. Es una estimación: el precio sale de lo que ya compraste.
 * [sinPrecio] son las retiradas de las que no se pudo estimar ningún precio (no suman).
 */
data class DesperdicioEuros(
    val importe: Double,
    val sinPrecio: Int,
    val totalTiradas: Int,
)

/**
 * Estima cuánto dinero se tiró en [mes] (1..12) de [anio]. Para cada retirada, el precio por unidad es:
 * 1) el de la compra más reciente de un producto con el mismo núcleo de nombre ("Leche" y "Leche entera");
 * 2) si no hay, la media por unidad de la misma categoría en tus tickets;
 * 3) si tampoco, no se puede estimar y cuenta como [DesperdicioEuros.sinPrecio].
 * Null si ese mes no se tiró nada.
 */
fun List<Retirada>.importeTiradoDe(anio: Int, mes: Int, lineas: List<LineaCompra>): DesperdicioEuros? {
    val tiradas = filter { !it.consumida && it.fecha.year == anio && it.fecha.month.ordinal + 1 == mes }
    if (tiradas.isEmpty()) return null

    val conPrecio = lineas.filter { it.unidades > 0 && it.importe > 0.0 }
    val mediaPorCategoria = conPrecio
        .mapNotNull { l -> ParserTicket.categoriaDe(l.nombre)?.let { it to l.importe / l.unidades } }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, precios) -> precios.average() }

    var importe = 0.0
    var sinPrecio = 0
    for (r in tiradas) {
        val nucleo = nucleoDeNombre(r.nombre)
        val reciente = conPrecio
            .filter { nucleo != null && nucleoDeNombre(it.nombre)?.let { n -> mismoNucleoDeNombre(n, nucleo) } == true }
            .maxByOrNull { it.fecha }
        val porUnidad = reciente?.let { it.importe / it.unidades } ?: mediaPorCategoria[r.categoria]
        if (porUnidad == null) sinPrecio++ else importe += porUnidad * r.unidades
    }
    return DesperdicioEuros(importe, sinPrecio, tiradas.size)
}
