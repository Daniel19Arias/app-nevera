package com.example.appnevera.data.supabase

import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.repository.InventarioRepository
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Inventario guardado en la tabla `alimentos` de Supabase.
 *
 * Mantiene una copia local para que la UI se actualice al instante; la copia solo
 * cambia cuando el servidor ha confirmado la operación, así nunca muestra algo
 * que no se guardó. Si una operación falla lanza la excepción de Ktor.
 */
class InventarioRepositorySupabase(
    private val client: HttpClient,
) : InventarioRepository {

    private val alimentos = MutableStateFlow<List<Alimento>>(emptyList())

    private companion object {
        val ID_VALIDO = Regex("^[A-Za-z0-9_-]{1,64}$")
    }

    override suspend fun refrescar() {
        val filas: List<AlimentoDto> = client.get("alimentos") {
            parameter("select", "*")
            parameter("order", "fecha_caducidad.asc")
        }.body()
        alimentos.value = filas.map { it.aDominio() }
    }

    override fun observarInventario(): Flow<List<Alimento>> =
        alimentos.map { lista -> lista.sortedBy { it.fechaCaducidad } }

    override suspend fun obtenerPorId(id: String): Alimento? =
        alimentos.value.firstOrNull { it.id == id }

    override suspend fun anadir(alimento: Alimento) {
        client.post("alimentos") {
            header("Prefer", "return=minimal")
            contentType(ContentType.Application.Json)
            setBody(alimento.aDto())
        }
        alimentos.update { it + alimento }
    }

    override suspend fun actualizar(alimento: Alimento) {
        require(ID_VALIDO.matches(alimento.id)) { "id no válido" }
        client.patch("alimentos") {
            parameter("id", "eq.${alimento.id}")
            header("Prefer", "return=minimal")
            contentType(ContentType.Application.Json)
            setBody(alimento.aDto())
        }
        alimentos.update { lista -> lista.map { if (it.id == alimento.id) alimento else it } }
    }

    override suspend fun eliminar(id: String) {
        require(ID_VALIDO.matches(id)) { "id no válido" }
        client.delete("alimentos") {
            parameter("id", "eq.$id")
        }
        alimentos.update { lista -> lista.filterNot { it.id == id } }
    }
}
