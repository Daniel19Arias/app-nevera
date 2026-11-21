package com.example.appnevera.domain.repository

import com.example.appnevera.domain.model.Retirada
import kotlinx.coroutines.flow.Flow

/** Registro de lo consumido y lo tirado, para medir el desperdicio. */
interface RetiradaRepository {
    fun observar(): Flow<List<Retirada>>

    /** Vuelve a cargar el registro desde su origen. */
    suspend fun refrescar()

    suspend fun anadir(retirada: Retirada)
}
