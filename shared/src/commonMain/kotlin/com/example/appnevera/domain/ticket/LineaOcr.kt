package com.example.appnevera.domain.ticket

import kotlin.math.abs

/** Una línea de texto reconocida por el OCR, con su posición en la imagen (en píxeles). */
data class LineaOcr(
    val texto: String,
    val izquierda: Int,
    val arriba: Int,
    val derecha: Int,
    val abajo: Int,
) {
    val centroY: Float get() = (arriba + abajo) / 2f
    val alto: Int get() = abajo - arriba
}

/**
 * Reconstruye las filas del ticket a partir de las líneas sueltas del OCR.
 *
 * Los tickets tienen columnas (cantidad, nombre, precio) y el OCR suele devolver cada
 * columna como un bloque distinto. Aquí se juntan las líneas que están a la misma altura
 * y se ordenan de izquierda a derecha, para obtener p. ej. "2 YOGUR NATURAL 1,35 2,70".
 */
fun agruparEnFilas(lineas: List<LineaOcr>): List<String> {
    val filas = mutableListOf<MutableList<LineaOcr>>()

    for (linea in lineas.filter { it.texto.isNotBlank() }.sortedBy { it.centroY }) {
        val ultima = filas.lastOrNull()
        if (ultima != null && estaEnLaMismaFila(ultima, linea)) {
            ultima += linea
        } else {
            filas += mutableListOf(linea)
        }
    }

    return filas.map { fila ->
        fila.sortedBy { it.izquierda }.joinToString(" ") { it.texto.trim() }
    }
}

private fun estaEnLaMismaFila(fila: List<LineaOcr>, linea: LineaOcr): Boolean {
    val centro = fila.map { it.centroY.toDouble() }.average()
    val alto = minOf(fila.map { it.alto.toDouble() }.average(), linea.alto.toDouble())
    return abs(linea.centroY - centro) <= alto * 0.5
}
