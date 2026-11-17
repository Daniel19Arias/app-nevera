package com.example.appnevera.data

import com.example.appnevera.domain.model.Gasto
import com.example.appnevera.domain.repository.GastoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class GastoRepositoryEnMemoria(
    inicial: List<Gasto> = emptyList(),
) : GastoRepository {

    private val items = MutableStateFlow(inicial)

    override fun observar(): Flow<List<Gasto>> = items

    override suspend fun refrescar() = Unit

    override suspend fun anadir(gasto: Gasto) {
        items.update { it + gasto }
    }

    override suspend fun eliminar(id: String) {
        items.update { lista -> lista.filterNot { it.id == id } }
    }
}
