package com.example.appnevera.data.supabase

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
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Fila de la tabla `ajustes` (una por usuario). El `user_id` lo pone Supabase con la sesión. */
@Serializable
internal data class AjustesDto(
    @SerialName("presupuesto_mensual") val presupuestoMensual: Double? = null,
)

class AjustesRepositorySupabase(private val client: HttpClient) : AjustesRepository {

    private val presupuesto = MutableStateFlow<Double?>(null)

    override fun observarPresupuesto(): Flow<Double?> = presupuesto

    override suspend fun refrescar() {
        val filas: List<AjustesDto> = client.get("ajustes") {
            parameter("select", "presupuesto_mensual")
        }.body()
        presupuesto.value = filas.firstOrNull()?.presupuestoMensual
    }

    override suspend fun guardarPresupuesto(euros: Double?) {
        // Una fila por usuario: si ya existe se actualiza (user_id sale de la sesión)
        client.post("ajustes") {
            parameter("on_conflict", "user_id")
            header("Prefer", "resolution=merge-duplicates,return=minimal")
            contentType(ContentType.Application.Json)
            setBody(AjustesDto(euros))
        }
        presupuesto.value = euros
    }
}
