package com.example.appnevera.domain.ticket

import kotlin.math.abs

/** Una línea de texto reconocida por el OCR, con su posición en la imagen (en píxeles). */
data class LineaOcr(
    val texto: String,
    val izquierda: Int,
    val arriba: Int,
    val derecha: Int,
    val abajo: Int,
    /** Inclinación de la línea (dy/dx); 0 si no se conoce. Sirve para corregir fotos torcidas. */
    val pendiente: Float = 0f,
) {
    val centroY: Float get() = (arriba + abajo) / 2f
    val alto: Int get() = abajo - arriba
    val centroX: Float get() = (izquierda + derecha) / 2f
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
    val validas = lineas.filter { it.texto.isNotBlank() }
    // Ticket torcido: se resta la inclinación típica para que las filas queden horizontales.
    val pendientes = validas.map { it.pendiente }.filter { it != 0f }.sorted()
    val inclinacion = if (pendientes.isEmpty()) 0f else pendientes[pendientes.size / 2]

    for (linea in validas.sortedBy { it.yCorregido(inclinacion) }) {
        val ultima = filas.lastOrNull()
        if (ultima != null && estaEnLaMismaFila(ultima, linea, inclinacion)) {
            ultima += linea
        } else {
            filas += mutableListOf(linea)
        }
    }

    return filas.map { fila ->
        fila.sortedBy { it.izquierda }.joinToString(" ") { it.texto.trim() }
    }
}

private fun estaEnLaMismaFila(fila: List<LineaOcr>, linea: LineaOcr, inclinacion: Float): Boolean {
    val centro = fila.map { it.yCorregido(inclinacion).toDouble() }.average()
    val alto = minOf(fila.map { it.alto.toDouble() }.average(), linea.alto.toDouble())
    return abs(linea.yCorregido(inclinacion) - centro) <= alto * 0.5
}

private fun LineaOcr.yCorregido(inclinacion: Float): Float = centroY - inclinacion * centroX
