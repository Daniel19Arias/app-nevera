package com.example.appnevera.domain.gastos

import com.example.appnevera.domain.model.Retirada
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
