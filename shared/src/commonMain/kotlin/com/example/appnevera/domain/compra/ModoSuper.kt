package com.example.appnevera.domain.compra

import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.ItemCompra
import com.example.appnevera.domain.ticket.ParserTicket
import kotlinx.datetime.plus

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

/**
 * Convierte un artículo comprado en un alimento de la nevera: categoría por el nombre, ubicación
 * propuesta (despensa para los secos, congelador para los congelados…) y caducidad por esa vida útil.
 */
fun alimentoDeCompra(nombre: String, hoy: kotlinx.datetime.LocalDate, unidades: Int = 1): com.example.appnevera.domain.model.Alimento {
    val categoria = ParserTicket.categoriaDe(nombre) ?: Categoria.OTROS
    val ubicacion = com.example.appnevera.domain.model.sugerirUbicacion(nombre, categoria)
    return com.example.appnevera.domain.model.Alimento(
        id = com.example.appnevera.domain.model.nuevoId(),
        nombre = nombre,
        codigoBarras = "",
        categoria = categoria,
        fechaCaducidad = hoy.plus(kotlinx.datetime.DatePeriod(days = ubicacion.diasVidaUtil(categoria))),
        fechaRegistro = hoy,
        cantidad = com.example.appnevera.domain.model.textoUnidades(unidades.coerceIn(1, 99)),
        ubicacion = ubicacion,
    )
}

/** ¿Parece comida? Si no se reconoce ("papel de cocina", "detergente"), por defecto no se mete en la nevera. */
fun pareceComida(nombre: String): Boolean = ParserTicket.categoriaDe(nombre) != null
