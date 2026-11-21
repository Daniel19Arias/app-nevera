package com.example.appnevera.domain.model

import kotlinx.datetime.LocalDate

/** Un alimento que sale de la nevera: se consumió ([consumida] = true) o se tiró. */
data class Retirada(
    val id: String,
    val fecha: LocalDate,
    val nombre: String,
    val categoria: Categoria,
    val unidades: Int,
    val consumida: Boolean,
)
