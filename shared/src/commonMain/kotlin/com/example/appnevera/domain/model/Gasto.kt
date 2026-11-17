package com.example.appnevera.domain.model

import kotlinx.datetime.LocalDate

/** Lo gastado en una compra: el total de un ticket. */
data class Gasto(
    val id: String,
    val fecha: LocalDate,
    val total: Double,
)
