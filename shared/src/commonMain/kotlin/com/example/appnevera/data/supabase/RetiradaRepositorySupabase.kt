package com.example.appnevera.data.supabase

import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.Retirada
import com.example.appnevera.domain.repository.RetiradaRepository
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
import kotlinx.serialization.Serializable

/** Fila de la tabla `retiradas`. El `user_id` lo pone Supabase con la sesión. */
@Serializable
internal data class RetiradaDto(
    val id: String,
    val fecha: LocalDate,
    val nombre: String,
    val categoria: Categoria = Categoria.OTROS,
    val unidades: Int,
    val motivo: String,
)

internal const val MOTIVO_CONSUMIDO = "CONSUMIDO"
internal const val MOTIVO_TIRADO = "TIRADO"

/** Registro de lo consumido y lo tirado, guardado en la tabla `retiradas` (solo ve las del usuario, por RLS). */
class RetiradaRepositorySupabase(private val client: HttpClient) : RetiradaRepository {

    private val items = MutableStateFlow<List<Retirada>>(emptyList())

    override fun observar(): Flow<List<Retirada>> = items

    override suspend fun refrescar() {
        val filas: List<RetiradaDto> = client.get("retiradas") {
            parameter("select", "id,fecha,nombre,categoria,unidades,motivo")
            parameter("order", "fecha.desc")
            parameter("limit", "5000")
        }.body()
        items.value = filas.map {
            Retirada(it.id, it.fecha, it.nombre, it.categoria, it.unidades, it.motivo == MOTIVO_CONSUMIDO)
        }
    }

    override suspend fun anadir(retirada: Retirada) {
        client.post("retiradas") {
            header("Prefer", "return=minimal")
            contentType(ContentType.Application.Json)
            setBody(
                RetiradaDto(
                    id = retirada.id,
                    fecha = retirada.fecha,
                    nombre = retirada.nombre,
                    categoria = retirada.categoria,
                    unidades = retirada.unidades,
                    motivo = if (retirada.consumida) MOTIVO_CONSUMIDO else MOTIVO_TIRADO,
                ),
            )
        }
        items.update { it + retirada }
    }

    override suspend fun eliminar(id: String) {
        client.delete("retiradas") {
            parameter("id", "eq.$id")
        }
        items.update { lista -> lista.filterNot { it.id == id } }
    }
}
