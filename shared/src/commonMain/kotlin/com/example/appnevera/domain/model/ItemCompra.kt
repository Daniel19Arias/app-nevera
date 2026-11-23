package com.example.appnevera.domain.model

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Producto agotado que hay que volver a comprar. */
data class ItemCompra(
    val id: String,
    val nombre: String,
    val nota: String,
    val marcado: Boolean = false,
    /** Unidades que hay que comprar. */
    val cantidad: Int = 1,
)

/** Identificador único para nuevos alimentos y elementos de compra. */
@OptIn(ExperimentalUuidApi::class)
fun nuevoId(): String = Uuid.random().toString()
