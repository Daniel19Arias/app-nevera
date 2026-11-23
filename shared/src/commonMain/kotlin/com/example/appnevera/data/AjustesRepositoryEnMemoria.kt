package com.example.appnevera.data

import com.example.appnevera.domain.avisos.ConfigAvisos
import com.example.appnevera.domain.model.Ubicacion
import com.example.appnevera.domain.recetas.RecetaPropia
import com.example.appnevera.domain.recetas.planNormalizado
import com.example.appnevera.domain.repository.AjustesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class AjustesRepositoryEnMemoria(
    presupuesto: Double? = null,
    ubicaciones: Map<String, Ubicacion> = emptyMap(),
    basicos: List<String> = emptyList(),
    recetasFavoritas: List<String> = emptyList(),
    avisos: ConfigAvisos = ConfigAvisos(),
    recetasPropias: List<RecetaPropia> = emptyList(),
    plan: Map<Int, String> = emptyMap(),
) : AjustesRepository {
    private val planSemana = MutableStateFlow(plan)
    private val propias = MutableStateFlow(recetasPropias)
    private val horario = MutableStateFlow(avisos)
    private val favoritas = MutableStateFlow(recetasFavoritas)
    private val casa = MutableStateFlow(basicos)
    private val valor = MutableStateFlow(presupuesto)
    private val sitios = MutableStateFlow(ubicaciones)

    override fun observarPresupuesto(): Flow<Double?> = valor

    override fun observarUbicaciones(): StateFlow<Map<String, Ubicacion>> = sitios

    override fun observarBasicos(): StateFlow<List<String>> = casa

    override fun observarRecetasFavoritas(): StateFlow<List<String>> = favoritas

    override fun observarRecetasPropias(): StateFlow<List<RecetaPropia>> = propias

    override suspend fun guardarRecetasPropias(recetas: List<RecetaPropia>) {
        propias.value = recetas
    }

    override fun observarPlan(): StateFlow<Map<Int, String>> = planSemana

    override suspend fun guardarPlan(plan: Map<Int, String>) {
        planSemana.value = planNormalizado(plan)
    }

    override fun observarAvisos(): StateFlow<ConfigAvisos> = horario

    override suspend fun guardarAvisos(config: ConfigAvisos) {
        horario.value = config.normalizada()
    }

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

    override suspend fun guardarRecetasFavoritas(nombres: List<String>) {
        favoritas.value = nombres
    }
}
