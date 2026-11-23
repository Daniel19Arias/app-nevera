package com.example.appnevera.data.supabase

import com.example.appnevera.domain.avisos.ConfigAvisos
import com.example.appnevera.domain.model.Ubicacion
import com.example.appnevera.domain.recetas.MAX_RECETAS_PROPIAS
import com.example.appnevera.domain.recetas.RecetaPropia
import com.example.appnevera.domain.recetas.planNormalizado
import com.example.appnevera.domain.repository.AjustesRepository
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Fila de la tabla `ajustes` (una por usuario), para leer. El `user_id` lo pone Supabase con la sesión. */
@Serializable
internal data class AjustesLecturaDto(
    @SerialName("presupuesto_mensual") val presupuestoMensual: Double? = null,
    val ubicaciones: Map<String, Ubicacion> = emptyMap(),
    val basicos: List<String> = emptyList(),
    @SerialName("recetas_favoritas") val recetasFavoritas: List<String> = emptyList(),
    @SerialName("recetas_propias") val recetasPropias: List<RecetaPropia> = emptyList(),
    @SerialName("plan_semanal") val planSemanal: Map<String, String> = emptyMap(),
    @SerialName("aviso_hora") val avisoHora: Int = 8,
    @SerialName("aviso_dias") val avisoDias: List<Int> = (1..7).toList(),
)

/** Solo el presupuesto: al guardar con "merge" las demás columnas no se tocan. */
@Serializable
internal data class AjustesDto(
    @SerialName("presupuesto_mensual") val presupuestoMensual: Double? = null,
)

/** Solo las recetas favoritas. */
@Serializable
internal data class RecetasFavoritasDto(@SerialName("recetas_favoritas") val recetasFavoritas: List<String>)

/** Solo el plan semanal (claves "1"…"7"). */
@Serializable
internal data class PlanDto(@SerialName("plan_semanal") val planSemanal: Map<String, String>)

/** Solo las recetas propias. */
@Serializable
internal data class RecetasPropiasDto(@SerialName("recetas_propias") val recetasPropias: List<RecetaPropia>)

/** Solo cuándo avisar. */
@Serializable
internal data class AvisosDto(
    @SerialName("aviso_hora") val avisoHora: Int,
    @SerialName("aviso_dias") val avisoDias: List<Int>,
)

/** Solo los básicos de casa. */
@Serializable
internal data class BasicosDto(val basicos: List<String>)

/** Solo las ubicaciones recordadas. */
@Serializable
internal data class UbicacionesDto(val ubicaciones: Map<String, Ubicacion>)

private const val MAX_UBICACIONES = 500
private const val MAX_BASICOS = 100

class AjustesRepositorySupabase(private val client: HttpClient) : AjustesRepository {

    private val presupuesto = MutableStateFlow<Double?>(null)
    private val sitios = MutableStateFlow<Map<String, Ubicacion>>(emptyMap())
    private val casa = MutableStateFlow<List<String>>(emptyList())
    private val favoritas = MutableStateFlow<List<String>>(emptyList())
    private val propias = MutableStateFlow<List<RecetaPropia>>(emptyList())
    private val planSemana = MutableStateFlow<Map<Int, String>>(emptyMap())
    private val horario = MutableStateFlow(ConfigAvisos())

    override fun observarPresupuesto(): Flow<Double?> = presupuesto

    override fun observarUbicaciones(): StateFlow<Map<String, Ubicacion>> = sitios

    override fun observarBasicos(): StateFlow<List<String>> = casa

    override fun observarRecetasFavoritas(): StateFlow<List<String>> = favoritas

    override fun observarRecetasPropias(): StateFlow<List<RecetaPropia>> = propias

    override fun observarPlan(): StateFlow<Map<Int, String>> = planSemana

    override fun observarAvisos(): StateFlow<ConfigAvisos> = horario

    override suspend fun refrescar() {
        val filas: List<AjustesLecturaDto> = client.get("ajustes") {
            parameter("select", "presupuesto_mensual,ubicaciones,basicos,recetas_favoritas,recetas_propias,plan_semanal,aviso_hora,aviso_dias")
        }.body()
        presupuesto.value = filas.firstOrNull()?.presupuestoMensual
        sitios.value = filas.firstOrNull()?.ubicaciones ?: emptyMap()
        casa.value = filas.firstOrNull()?.basicos ?: emptyList()
        favoritas.value = filas.firstOrNull()?.recetasFavoritas ?: emptyList()
        propias.value = filas.firstOrNull()?.recetasPropias ?: emptyList()
        planSemana.value = planNormalizado(
            filas.firstOrNull()?.planSemanal.orEmpty().mapNotNull { (k, v) -> k.toIntOrNull()?.let { it to v } }.toMap(),
        )
        horario.value = filas.firstOrNull()?.let { ConfigAvisos(it.avisoHora, it.avisoDias.toSet()).normalizada() } ?: ConfigAvisos()
    }

    override suspend fun guardarPresupuesto(euros: Double?) {
        guardar(AjustesDto(euros))
        presupuesto.value = euros
    }

    override suspend fun recordarUbicacion(clave: String, ubicacion: Ubicacion) {
        // Se mantiene el tamaño acotado: si se llena, se olvidan las más antiguas
        val nuevo = (sitios.value - clave + (clave to ubicacion)).entries.toList().takeLast(MAX_UBICACIONES)
            .associate { it.key to it.value }
        guardar(UbicacionesDto(nuevo))
        sitios.value = nuevo
    }

    override suspend fun guardarBasicos(nombres: List<String>) {
        val limpios = nombres.map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_BASICOS)
        guardar(BasicosDto(limpios))
        casa.value = limpios
    }

    override suspend fun guardarRecetasPropias(recetas: List<RecetaPropia>) {
        val acotadas = recetas.take(MAX_RECETAS_PROPIAS)
        guardar(RecetasPropiasDto(acotadas))
        propias.value = acotadas
    }

    override suspend fun guardarPlan(plan: Map<Int, String>) {
        val limpio = planNormalizado(plan)
        guardar(PlanDto(limpio.mapKeys { it.key.toString() }))
        planSemana.value = limpio
    }

    override suspend fun guardarAvisos(config: ConfigAvisos) {
        val c = config.normalizada()
        guardar(AvisosDto(c.hora, c.dias.sorted()))
        horario.value = c
    }

    override suspend fun guardarRecetasFavoritas(nombres: List<String>) {
        val limpias = nombres.distinct().take(MAX_BASICOS)
        guardar(RecetasFavoritasDto(limpias))
        favoritas.value = limpias
    }

    // Una fila por usuario: si ya existe se actualiza (user_id sale de la sesión)
    private suspend inline fun <reified T> guardar(cuerpo: T) {
        client.post("ajustes") {
            parameter("on_conflict", "user_id")
            header("Prefer", "resolution=merge-duplicates,return=minimal")
            contentType(ContentType.Application.Json)
            setBody(cuerpo)
        }
    }
}
