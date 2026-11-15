package com.example.appnevera.data.remote

import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.fechaDeHoy
import com.example.appnevera.domain.repository.AlimentoRemoteDataSource
import com.example.appnevera.domain.repository.ProductoNoEncontradoException
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.datetime.LocalDate

/** Cliente de la API pública de Open Food Facts (https://world.openfoodfacts.org). */
class OpenFoodFactsApi(
    private val client: HttpClient = crearHttpClient(),
    private val hoy: () -> LocalDate = ::fechaDeHoy,
) : AlimentoRemoteDataSource {

    override suspend fun obtenerProductoPorCodigo(codigo: String): Alimento {
        val codigoLimpio = codigo.trim()
        require(codigoLimpio.isNotEmpty() && codigoLimpio.all { it.isDigit() }) {
            "El código de barras debe ser numérico: '$codigo'"
        }

        val respuesta = client.get("$BASE_URL/api/v2/product/$codigoLimpio.json") {
            parameter("fields", CAMPOS)
        }

        if (respuesta.status == HttpStatusCode.NotFound) {
            throw ProductoNoEncontradoException(codigoLimpio)
        }
        if (!respuesta.status.isSuccess()) {
            error("Open Food Facts respondió con ${respuesta.status}")
        }

        val cuerpo: OpenFoodFactsResponse = respuesta.body()
        val producto = cuerpo.product
        if (cuerpo.status != 1 || producto == null) {
            throw ProductoNoEncontradoException(codigoLimpio)
        }

        return producto.aAlimento(codigoLimpio, hoy())
    }

    private companion object {
        const val BASE_URL = "https://world.openfoodfacts.org"
        const val CAMPOS = "product_name,image_url,categories_tags,expiration_date"
    }
}
