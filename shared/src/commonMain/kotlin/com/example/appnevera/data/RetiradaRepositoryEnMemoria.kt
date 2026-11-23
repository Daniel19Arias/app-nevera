package com.example.appnevera.data

import com.example.appnevera.domain.model.Retirada
import com.example.appnevera.domain.repository.RetiradaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class RetiradaRepositoryEnMemoria(inicial: List<Retirada> = emptyList()) : RetiradaRepository {
    private val items = MutableStateFlow(inicial)

    override fun observar(): Flow<List<Retirada>> = items

    override suspend fun refrescar() = Unit

    override suspend fun anadir(retirada: Retirada) {
        items.update { it + retirada }
    }

    override suspend fun eliminar(id: String) {
        items.update { lista -> lista.filterNot { it.id == id } }
    }
}
