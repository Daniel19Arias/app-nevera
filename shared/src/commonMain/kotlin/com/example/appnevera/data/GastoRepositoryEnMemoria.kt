package com.example.appnevera.data

import com.example.appnevera.domain.model.Gasto
import com.example.appnevera.domain.model.LineaCompra
import com.example.appnevera.domain.repository.GastoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class GastoRepositoryEnMemoria(
    inicial: List<Gasto> = emptyList(),
) : GastoRepository {

    private val items = MutableStateFlow(inicial)

    override fun observar(): Flow<List<Gasto>> = items

    private val lineas = MutableStateFlow<List<LineaCompra>>(emptyList())

    override fun observarLineas(): Flow<List<LineaCompra>> = lineas

    override suspend fun anadirLineas(lineas: List<LineaCompra>) {
        this.lineas.update { it + lineas }
    }

    override suspend fun refrescar() = Unit

    override suspend fun anadir(gasto: Gasto) {
        items.update { it + gasto }
    }

    override suspend fun eliminar(id: String) {
        lineas.update { l -> l.filterNot { it.gastoId == id } }
        items.update { lista -> lista.filterNot { it.id == id } }
    }
}
