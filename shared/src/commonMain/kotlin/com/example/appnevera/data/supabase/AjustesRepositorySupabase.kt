package com.example.appnevera.data.supabase

import com.example.appnevera.domain.model.Ubicacion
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
)

/** Solo el presupuesto: al guardar con "merge" las demás columnas no se tocan. */
@Serializable
internal data class AjustesDto(
    @SerialName("presupuesto_mensual") val presupuestoMensual: Double? = null,
)

/** Solo las ubicaciones recordadas. */
@Serializable
internal data class UbicacionesDto(val ubicaciones: Map<String, Ubicacion>)

private const val MAX_UBICACIONES = 500

class AjustesRepositorySupabase(private val client: HttpClient) : AjustesRepository {

    private val presupuesto = MutableStateFlow<Double?>(null)
    private val sitios = MutableStateFlow<Map<String, Ubicacion>>(emptyMap())

    override fun observarPresupuesto(): Flow<Double?> = presupuesto

    override fun observarUbicaciones(): StateFlow<Map<String, Ubicacion>> = sitios

    override suspend fun refrescar() {
        val filas: List<AjustesLecturaDto> = client.get("ajustes") {
            parameter("select", "presupuesto_mensual,ubicaciones")
        }.body()
        presupuesto.value = filas.firstOrNull()?.presupuestoMensual
        sitios.value = filas.firstOrNull()?.ubicaciones ?: emptyMap()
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
