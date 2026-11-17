package com.example.appnevera.domain.gastos

import com.example.appnevera.domain.model.Gasto
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

val NOMBRES_MES = listOf(
    "enero", "febrero", "marzo", "abril", "mayo", "junio",
    "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
)

/** Lo gastado en un mes: [total] en euros y número de compras (tickets). */
data class ResumenMes(
    val anio: Int,
    val mes: Int,
    val total: Double,
    val compras: Int,
) {
    val nombreMes: String get() = NOMBRES_MES[mes - 1]
}

/** Suma lo gastado en [mes] (1..12) de [anio]. */
fun List<Gasto>.resumenDe(anio: Int, mes: Int): ResumenMes {
    val delMes = filter { it.fecha.year == anio && it.fecha.month.ordinal + 1 == mes }
    // Se suma en céntimos para no arrastrar errores de decimales
    val centimos = delMes.sumOf { (it.total * 100).roundToLong() }
    return ResumenMes(anio, mes, centimos / 100.0, delMes.size)
}

fun mesAnterior(anio: Int, mes: Int): Pair<Int, Int> = if (mes == 1) (anio - 1) to 12 else anio to (mes - 1)

fun mesSiguiente(anio: Int, mes: Int): Pair<Int, Int> = if (mes == 12) (anio + 1) to 1 else anio to (mes + 1)

/** "52,59 €" (coma decimal, siempre dos decimales). */
fun formatearEuros(valor: Double): String {
    val centimos = (valor * 100).roundToLong()
    val euros = centimos / 100
    val resto = abs(centimos % 100).toString().padStart(2, '0')
    return "$euros,$resto €"
}

/** "+12 %" o "-5 %" respecto al mes anterior; null si el mes anterior no tiene gastos. */
fun variacionRespecto(actual: ResumenMes, anterior: ResumenMes): String? {
    if (anterior.total <= 0.0) return null
    val pct = ((actual.total - anterior.total) / anterior.total * 100).roundToInt()
    return if (pct > 0) "+$pct %" else "$pct %"
}
