package com.example.appnevera.data

import com.example.appnevera.domain.repository.AjustesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class AjustesRepositoryEnMemoria(presupuesto: Double? = null) : AjustesRepository {
    private val valor = MutableStateFlow(presupuesto)

    override fun observarPresupuesto(): Flow<Double?> = valor

    override suspend fun refrescar() = Unit

    override suspend fun guardarPresupuesto(euros: Double?) {
        valor.value = euros
    }
}
