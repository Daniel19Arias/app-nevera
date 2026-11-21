package com.example.appnevera.domain.repository

import kotlinx.coroutines.flow.Flow

/** Ajustes del usuario. De momento, solo el presupuesto mensual de compra. */
interface AjustesRepository {
    /** Presupuesto mensual en euros, o null si no hay. */
    fun observarPresupuesto(): Flow<Double?>

    suspend fun refrescar()

    /** Guarda el presupuesto; null lo quita. */
    suspend fun guardarPresupuesto(euros: Double?)
}
