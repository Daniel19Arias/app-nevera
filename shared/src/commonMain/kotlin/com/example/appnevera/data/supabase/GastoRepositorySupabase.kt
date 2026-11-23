package com.example.appnevera.data.supabase

import com.example.appnevera.domain.model.Gasto
import com.example.appnevera.domain.model.LineaCompra
import com.example.appnevera.domain.repository.GastoRepository
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Fila de la tabla `gastos`. El `user_id` lo pone Supabase con la sesión (por eso no se envía). */
@Serializable
internal data class GastoDto(
    val id: String,
    val fecha: LocalDate,
    val total: Double,
)

/** Fila de la tabla `compras_lineas`. */
@Serializable
internal data class LineaCompraDto(
    val fecha: LocalDate,
    val nombre: String,
    val unidades: Int,
    val importe: Double,
    @SerialName("gasto_id") val gastoId: String? = null,
)

/** Gastos guardados en la tabla `gastos` de Supabase (solo ve los del usuario con sesión, por RLS). */
class GastoRepositorySupabase(
    private val client: HttpClient,
) : GastoRepository {

    private val items = MutableStateFlow<List<Gasto>>(emptyList())

    override fun observar(): Flow<List<Gasto>> = items

    override suspend fun refrescar() {
        val filas: List<GastoDto> = client.get("gastos") {
            parameter("select", "id,fecha,total")
            parameter("order", "fecha.asc")
        }.body()
        items.value = filas.map { Gasto(it.id, it.fecha, it.total) }
        val lineas: List<LineaCompraDto> = client.get("compras_lineas") {
            parameter("select", "fecha,nombre,unidades,importe,gasto_id")
            parameter("order", "fecha.desc")
            parameter("limit", "2000")
        }.body()
        historial.value = lineas.map { LineaCompra(it.fecha, it.nombre, it.unidades, it.importe, it.gastoId) }
    }

    private val historial = MutableStateFlow<List<LineaCompra>>(emptyList())

    override fun observarLineas(): Flow<List<LineaCompra>> = historial

    override suspend fun anadir(gasto: Gasto) {
        client.post("gastos") {
            header("Prefer", "return=minimal")
            contentType(ContentType.Application.Json)
            setBody(GastoDto(gasto.id, gasto.fecha, gasto.total))
        }
        items.update { it + gasto }
    }

    override suspend fun anadirLineas(lineas: List<LineaCompra>) {
        if (lineas.isEmpty()) return
        client.post("compras_lineas") {
            header("Prefer", "return=minimal")
            contentType(ContentType.Application.Json)
            setBody(lineas.map { LineaCompraDto(it.fecha, it.nombre, it.unidades, it.importe, it.gastoId) })
        }
        historial.update { it + lineas }
    }

    override suspend fun eliminar(id: String) {
        client.delete("gastos") {
            parameter("id", "eq.$id")
        }
        // La base de datos borra en cascada las líneas de ese gasto; aquí se refleja igual
        historial.update { lineas -> lineas.filterNot { it.gastoId == id } }
        items.update { lista -> lista.filterNot { it.id == id } }
    }
}
