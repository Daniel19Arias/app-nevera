package com.example.appnevera.data.supabase

import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.ItemCompra
import com.example.appnevera.domain.model.Ubicacion
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Fila de la tabla `alimentos` (ver supabase/schema.sql). */
@Serializable
internal data class AlimentoDto(
    val id: String,
    val nombre: String,
    @SerialName("codigo_barras") val codigoBarras: String = "",
    val categoria: Categoria = Categoria.OTROS,
    @SerialName("fecha_caducidad") val fechaCaducidad: LocalDate,
    @SerialName("fecha_registro") val fechaRegistro: LocalDate,
    @SerialName("imagen_url") val imagenUrl: String? = null,
    val cantidad: String = "1 ud",
    @SerialName("sin_gluten") val sinGluten: Boolean = false,
    val ubicacion: Ubicacion = Ubicacion.NEVERA,
    @SerialName("fecha_leida") val fechaLeida: Boolean = false,
)

internal fun AlimentoDto.aDominio() = Alimento(
    id = id,
    nombre = nombre,
    codigoBarras = codigoBarras,
    categoria = categoria,
    fechaCaducidad = fechaCaducidad,
    fechaRegistro = fechaRegistro,
    imagenUrl = imagenUrl,
    cantidad = cantidad,
    sinGluten = sinGluten,
    ubicacion = ubicacion,
    fechaLeida = fechaLeida,
)

internal fun Alimento.aDto() = AlimentoDto(
    id = id,
    nombre = nombre,
    codigoBarras = codigoBarras,
    categoria = categoria,
    fechaCaducidad = fechaCaducidad,
    fechaRegistro = fechaRegistro,
    imagenUrl = imagenUrl,
    cantidad = cantidad,
    sinGluten = sinGluten,
    ubicacion = ubicacion,
    fechaLeida = fechaLeida,
)

/** Fila de la tabla `lista_compra`. */
@Serializable
internal data class ItemCompraDto(
    val id: String,
    val nombre: String,
    val nota: String = "",
    val marcado: Boolean = false,
    val cantidad: Int = 1,
)

internal fun ItemCompraDto.aDominio() = ItemCompra(id = id, nombre = nombre, nota = nota, marcado = marcado, cantidad = cantidad)

internal fun ItemCompra.aDto() = ItemCompraDto(id = id, nombre = nombre, nota = nota, marcado = marcado, cantidad = cantidad)

/** Solo el campo que cambia al marcar/desmarcar un elemento de la compra. */
@Serializable
internal data class MarcadoDto(val marcado: Boolean)

/** Solo la cantidad de un artículo de la compra. */
@Serializable
internal data class CantidadDto(val cantidad: Int)
