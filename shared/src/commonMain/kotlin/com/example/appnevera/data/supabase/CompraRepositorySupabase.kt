package com.example.appnevera.data.supabase

import com.example.appnevera.domain.model.ItemCompra
import com.example.appnevera.domain.repository.CompraRepository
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
import kotlinx.coroutines.flow.update

/** Lista de la compra guardada en la tabla `lista_compra` de Supabase. */
class CompraRepositorySupabase(
    private val client: HttpClient,
) : CompraRepository {

    private val items = MutableStateFlow<List<ItemCompra>>(emptyList())

    override fun observar(): Flow<List<ItemCompra>> = items

    override suspend fun refrescar() {
        val filas: List<ItemCompraDto> = client.get("lista_compra") {
            parameter("select", "*")
            parameter("order", "created_at.asc")
        }.body()
        items.value = filas.map { it.aDominio() }
    }

    override suspend fun anadir(item: ItemCompra) {
        client.post("lista_compra") {
            header("Prefer", "return=minimal")
            contentType(ContentType.Application.Json)
            setBody(item.aDto())
        }
        items.update { it + item }
    }

    override suspend fun alternarMarcado(id: String) {
        val actual = items.value.firstOrNull { it.id == id } ?: return
        val nuevoValor = !actual.marcado
        client.patch("lista_compra") {
            parameter("id", "eq.$id")
            header("Prefer", "return=minimal")
            contentType(ContentType.Application.Json)
            setBody(MarcadoDto(nuevoValor))
        }
        items.update { lista -> lista.map { if (it.id == id) it.copy(marcado = nuevoValor) else it } }
    }

    override suspend fun actualizarCantidad(id: String, cantidad: Int) {
        if (items.value.none { it.id == id }) return
        client.patch("lista_compra") {
            parameter("id", "eq.$id")
            header("Prefer", "return=minimal")
            contentType(ContentType.Application.Json)
            setBody(CantidadDto(cantidad))
        }
        items.update { lista -> lista.map { if (it.id == id) it.copy(cantidad = cantidad) else it } }
    }

    override suspend fun eliminar(id: String) {
        client.delete("lista_compra") {
            parameter("id", "eq.$id")
        }
        items.update { lista -> lista.filterNot { it.id == id } }
    }
}
