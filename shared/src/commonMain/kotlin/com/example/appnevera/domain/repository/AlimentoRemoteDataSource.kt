package com.example.appnevera.domain.repository

import com.example.appnevera.domain.model.Alimento

/** El código de barras no corresponde a ningún producto conocido. */
class ProductoNoEncontradoException(val codigo: String) :
    Exception("No se encontró ningún producto con el código $codigo")

/** Fuente remota capaz de resolver un código de barras en un [Alimento]. */
interface AlimentoRemoteDataSource {

    /**
     * Consulta el producto asociado a [codigo].
     *
     * @throws ProductoNoEncontradoException si el código no existe.
     * @throws IllegalArgumentException si [codigo] no es numérico.
     * @throws Exception ante errores de red o respuestas inválidas.
     */
    suspend fun obtenerProductoPorCodigo(codigo: String): Alimento
}
