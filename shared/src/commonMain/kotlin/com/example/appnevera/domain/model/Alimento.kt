package com.example.appnevera.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

@Serializable
data class Alimento(
    val id: String,
    val nombre: String,
    val codigoBarras: String,
    val categoria: Categoria = Categoria.OTROS,
    val fechaCaducidad: LocalDate,
    val fechaRegistro: LocalDate,
    val imagenUrl: String? = null,
    /** Cantidad en texto libre, p. ej. "2 uds" o "1 bandeja". */
    val cantidad: String = "1 ud",
    val sinGluten: Boolean = false,
)

/**
 * Categoría del alimento.
 *
 * [diasVidaUtil] es la vida útil estimada que se usa como fecha de caducidad
 * por defecto cuando el producto no trae una fecha de caducidad real.
 */
@Serializable
enum class Categoria(val etiqueta: String, val diasVidaUtil: Int) {
    LACTEOS("Lácteos", 10),
    CARNE("Carnes", 4),
    PESCADO("Pescado", 3),
    FRUTA("Frutas", 7),
    VERDURA("Verduras", 7),
    BEBIDAS("Bebidas", 30),
    CONGELADOS("Congelados", 90),
    SALSAS("Salsas", 30),
    OTROS("Otros", 14),
}
