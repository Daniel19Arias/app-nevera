package com.example.appnevera.data

import com.example.appnevera.domain.model.ItemCompra
import com.example.appnevera.domain.repository.CompraRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class CompraRepositoryEnMemoria(
    inicial: List<ItemCompra> = emptyList(),
) : CompraRepository {

    private val items = MutableStateFlow(inicial)

    override fun observar(): Flow<List<ItemCompra>> = items

    override suspend fun refrescar() = Unit

    override suspend fun anadir(item: ItemCompra) {
        items.update { it + item }
    }

    override suspend fun alternarMarcado(id: String) {
        items.update { lista -> lista.map { if (it.id == id) it.copy(marcado = !it.marcado) else it } }
    }

    override suspend fun actualizarCantidad(id: String, cantidad: Int) {
        items.update { lista -> lista.map { if (it.id == id) it.copy(cantidad = cantidad) else it } }
    }

    override suspend fun eliminar(id: String) {
        items.update { lista -> lista.filterNot { it.id == id } }
    }
}
