package com.example.appnevera.domain.compra

import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.ItemCompra
import com.example.appnevera.domain.ticket.ParserTicket

/** Un tramo de la lista de la compra: los artículos de una misma sección de la tienda. */
data class SeccionCompra(val titulo: String, val items: List<ItemCompra>)

private const val OTRAS_COSAS = "Otras cosas"

// Orden en que se suele recorrer un súper: fresco primero, congelados al final
private val ORDEN = listOf(
    Categoria.FRUTA, Categoria.VERDURA, Categoria.CARNE, Categoria.PESCADO, Categoria.LACTEOS,
    Categoria.SALSAS, Categoria.BEBIDAS, Categoria.OTROS, Categoria.CONGELADOS,
)

/**
 * Agrupa los artículos pendientes por sección de tienda, en el orden en que se recorre un súper.
 * Lo que no se reconoce (sal, papel de cocina…) va al final, en "Otras cosas".
 * Dentro de cada sección: orden alfabético.
 */
fun seccionesDeCompra(pendientes: List<ItemCompra>): List<SeccionCompra> {
    val porCategoria = pendientes.groupBy { ParserTicket.categoriaDe(it.nombre) }
    val secciones = ORDEN.mapNotNull { cat ->
        // OTROS no es una sección real: se junta con los no reconocidos
        if (cat == Categoria.OTROS) return@mapNotNull null
        porCategoria[cat]?.let { SeccionCompra(cat.etiqueta, it.sortedBy { i -> i.nombre.lowercase() }) }
    }
    val resto = (porCategoria[null].orEmpty() + porCategoria[Categoria.OTROS].orEmpty())
        .sortedBy { it.nombre.lowercase() }
    return if (resto.isEmpty()) secciones else secciones + SeccionCompra(OTRAS_COSAS, resto)
}
