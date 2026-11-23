package com.example.appnevera.domain.repository

import com.example.appnevera.domain.model.ItemCompra
import kotlinx.coroutines.flow.Flow

/** Lista de la compra: productos agotados que hay que volver a comprar. */
interface CompraRepository {

    fun observar(): Flow<List<ItemCompra>>

    /** Vuelve a cargar la lista desde su origen. */
    suspend fun refrescar()

    suspend fun anadir(item: ItemCompra)

    /** Marca o desmarca un elemento. No hace nada si el id no existe. */
    suspend fun alternarMarcado(id: String)

    /** Cambia cuántas unidades hay que comprar de un artículo. No hace nada si el id no existe. */
    suspend fun actualizarCantidad(id: String, cantidad: Int)

    suspend fun eliminar(id: String)
}
