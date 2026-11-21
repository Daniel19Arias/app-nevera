package com.example.appnevera.data.remote

import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.nuevoId
import com.example.appnevera.domain.model.sugerirUbicacion
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class OpenFoodFactsResponse(
    val code: String? = null,
    val status: Int = 0,
    val product: OpenFoodFactsProduct? = null,
)

@Serializable
internal data class OpenFoodFactsProduct(
    @SerialName("product_name") val nombre: String? = null,
    @SerialName("image_url") val imagenUrl: String? = null,
    @SerialName("categories_tags") val categorias: List<String> = emptyList(),
    @SerialName("expiration_date") val fechaCaducidad: String? = null,
    @SerialName("labels_tags") val etiquetas: List<String> = emptyList(),
    @SerialName("allergens_tags") val alergenos: List<String> = emptyList(),
)

/**
 * Convierte el producto de Open Food Facts en un [Alimento].
 *
 * Open Food Facts casi nunca trae fecha de caducidad (depende de cada lote),
 * así que si no hay una fecha ISO válida se estima con la vida útil de la categoría.
 */
internal fun OpenFoodFactsProduct.aAlimento(codigo: String, hoy: LocalDate): Alimento {
    val categoria = categorias.aCategoria()
    val nombreFinal = nombre?.takeIf { it.isNotBlank() }?.trim() ?: "Producto $codigo"
    val ubicacion = sugerirUbicacion(nombreFinal, categoria)
    val caducidad = fechaCaducidad
        ?.trim()
        ?.let { texto -> runCatching { LocalDate.parse(texto) }.getOrNull() }
        ?: hoy.plus(DatePeriod(days = ubicacion.diasVidaUtil(categoria)))

    return Alimento(
        id = nuevoId(),
        nombre = nombreFinal,
        codigoBarras = codigo,
        categoria = categoria,
        fechaCaducidad = caducidad,
        fechaRegistro = hoy,
        imagenUrl = imagenUrl?.takeIf { it.isNotBlank() },
        sinGluten = esSinGluten(),
        ubicacion = ubicacion,
    )
}

/** Sin gluten si lleva la etiqueta "gluten-free" y no declara gluten entre los alérgenos. */
internal fun OpenFoodFactsProduct.esSinGluten(): Boolean =
    etiquetas.any { it.contains("gluten-free") || it.contains("no-gluten") || it.contains("sin-gluten") } &&
        alergenos.none { it == "en:gluten" }

/** Mapea las etiquetas de Open Food Facts (p. ej. "en:dairies") a nuestra [Categoria]. */
internal fun List<String>.aCategoria(): Categoria {
    fun contiene(vararg claves: String) = any { etiqueta -> claves.any { etiqueta.contains(it) } }

    return when {
        contiene("frozen") -> Categoria.CONGELADOS
        contiene("dairies", "milk", "cheese", "yogurt", "yoghurt", "butter", "cream") -> Categoria.LACTEOS
        contiene("meat", "poultry", "sausage", "ham", "charcuterie") -> Categoria.CARNE
        contiene("fish", "seafood") -> Categoria.PESCADO
        contiene("fruit") -> Categoria.FRUTA
        contiene("vegetable") -> Categoria.VERDURA
        contiene("beverage", "drink", "juice", "water") -> Categoria.BEBIDAS
        contiene("sauce", "condiment") -> Categoria.SALSAS
        else -> Categoria.OTROS
    }
}
