package com.example.appnevera.domain.repository

import com.example.appnevera.domain.model.Gasto
import com.example.appnevera.domain.model.LineaCompra
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Gastos (total de cada ticket) para el informe mensual. */
interface GastoRepository {

    fun observar(): Flow<List<Gasto>>

    /** Vuelve a cargar los gastos desde su origen. */
    suspend fun refrescar()

    suspend fun anadir(gasto: Gasto)

    suspend fun eliminar(id: String)

    /** Guarda las líneas de un ticket para las estadísticas del informe. Por defecto no hace nada. */
    suspend fun anadirLineas(lineas: List<LineaCompra>) {}

    /** Historial de líneas de ticket, para seguir el precio de cada producto. Por defecto vacío. */
    fun observarLineas(): Flow<List<LineaCompra>> = flowOf(emptyList())
}
