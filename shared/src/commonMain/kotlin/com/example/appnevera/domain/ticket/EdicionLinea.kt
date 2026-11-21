package com.example.appnevera.domain.ticket

import com.example.appnevera.domain.model.textoUnidades
import com.example.appnevera.domain.model.unidades

/** Corrección manual de una línea leída por el OCR: nombre, unidades e importe. */
data class EdicionLinea(
    val nombre: String,
    val unidades: Int,
    val importe: Double?,
)

/** Los valores actuales de la línea, para rellenar el formulario de edición. */
fun LineaTicket.comoEdicion() = EdicionLinea(alimento.nombre, alimento.unidades(), importe)

/**
 * Aplica la corrección. Un nombre vacío se ignora; las unidades solo reescriben el texto
 * de cantidad si cambian (así "500 g" no se pierde); un importe no positivo se descarta.
 */
fun LineaTicket.editada(e: EdicionLinea): LineaTicket {
    val nombre = e.nombre.trim().ifEmpty { alimento.nombre }
    val unidades = e.unidades.coerceIn(1, 99)
    val cantidad = if (unidades == alimento.unidades()) alimento.cantidad else textoUnidades(unidades)
    return copy(
        alimento = alimento.copy(nombre = nombre, cantidad = cantidad),
        importe = e.importe?.takeIf { it > 0.0 },
    )
}
