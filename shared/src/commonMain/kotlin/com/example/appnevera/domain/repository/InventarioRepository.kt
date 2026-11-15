package com.example.appnevera.domain.repository

import com.example.appnevera.domain.model.Alimento
import kotlinx.coroutines.flow.Flow

interface InventarioRepository {

    /** Vuelve a cargar el inventario desde su origen (p. ej. la base de datos en la nube). */
    suspend fun refrescar()

    /** Alimentos de la nevera, ordenados por fecha de caducidad ascendente (los más próximos primero). */
    fun observarInventario(): Flow<List<Alimento>>

    /** Devuelve un alimento por id, o null si no existe. */
    suspend fun obtenerPorId(id: String): Alimento?

    /** Añade un alimento (p. ej. tras escanear un código de barras). */
    suspend fun anadir(alimento: Alimento)

    /** Actualiza un alimento existente. No hace nada si el id no existe. */
    suspend fun actualizar(alimento: Alimento)

    /** Elimina un alimento por id. */
    suspend fun eliminar(id: String)
}
