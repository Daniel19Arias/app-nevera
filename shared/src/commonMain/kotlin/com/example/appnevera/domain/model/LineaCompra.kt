package com.example.appnevera.domain.model

import kotlinx.datetime.LocalDate

/** Una línea de un ticket guardada para las estadísticas del informe (más comprado, más caro...). */
data class LineaCompra(
    val fecha: LocalDate,
    val nombre: String,
    val unidades: Int,
    val importe: Double,
    /** Gasto (ticket) del que viene la línea; null si se guardó sin total. */
    val gastoId: String? = null,
)
