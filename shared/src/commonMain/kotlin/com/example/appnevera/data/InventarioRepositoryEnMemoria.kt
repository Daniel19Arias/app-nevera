package com.example.appnevera.data

import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.repository.InventarioRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Implementación temporal en memoria. Se sustituirá por SQLDelight/Room para persistir. */
class InventarioRepositoryEnMemoria(
    inicial: List<Alimento> = emptyList(),
) : InventarioRepository {

    private val alimentos = MutableStateFlow(inicial.associateBy { it.id })

    override suspend fun refrescar() = Unit

    override fun observarInventario(): Flow<List<Alimento>> =
        alimentos.map { mapa -> mapa.values.sortedBy { it.fechaCaducidad } }

    override suspend fun obtenerPorId(id: String): Alimento? = alimentos.value[id]

    override suspend fun anadir(alimento: Alimento) {
        alimentos.update { it + (alimento.id to alimento) }
    }

    override suspend fun actualizar(alimento: Alimento) {
        alimentos.update { if (alimento.id in it) it + (alimento.id to alimento) else it }
    }

    override suspend fun eliminar(id: String) {
        alimentos.update { it - id }
    }
}
