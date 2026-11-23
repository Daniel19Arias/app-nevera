package com.example.appnevera.data

import com.example.appnevera.domain.model.Ubicacion
import com.example.appnevera.domain.repository.AjustesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class AjustesRepositoryEnMemoria(
    presupuesto: Double? = null,
    ubicaciones: Map<String, Ubicacion> = emptyMap(),
    basicos: List<String> = emptyList(),
) : AjustesRepository {
    private val casa = MutableStateFlow(basicos)
    private val valor = MutableStateFlow(presupuesto)
    private val sitios = MutableStateFlow(ubicaciones)

    override fun observarPresupuesto(): Flow<Double?> = valor

    override fun observarUbicaciones(): StateFlow<Map<String, Ubicacion>> = sitios

    override fun observarBasicos(): StateFlow<List<String>> = casa

    override suspend fun refrescar() = Unit

    override suspend fun guardarPresupuesto(euros: Double?) {
        valor.value = euros
    }

    override suspend fun recordarUbicacion(clave: String, ubicacion: Ubicacion) {
        sitios.value = sitios.value + (clave to ubicacion)
    }

    override suspend fun guardarBasicos(nombres: List<String>) {
        casa.value = nombres
    }
}
