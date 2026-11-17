package com.example.appnevera.domain.repository

import com.example.appnevera.domain.model.Gasto
import kotlinx.coroutines.flow.Flow

/** Gastos (total de cada ticket) para el informe mensual. */
interface GastoRepository {

    fun observar(): Flow<List<Gasto>>

    /** Vuelve a cargar los gastos desde su origen. */
    suspend fun refrescar()

    suspend fun anadir(gasto: Gasto)

    suspend fun eliminar(id: String)
}
