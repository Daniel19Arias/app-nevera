package com.example.appnevera.data.remote

import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.repository.ProductoNoEncontradoException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

class OpenFoodFactsApiTest {

    private val hoy = LocalDate.parse("2026-11-13")
    private val cabeceraJson = headersOf(HttpHeaders.ContentType, "application/json")

    private fun api(cuerpo: String, estado: HttpStatusCode = HttpStatusCode.OK): OpenFoodFactsApi {
        val motor = MockEngine { respond(cuerpo, estado, cabeceraJson) }
        val cliente = HttpClient(motor) {
            install(ContentNegotiation) { json(jsonOpenFoodFacts) }
        }
        return OpenFoodFactsApi(client = cliente, hoy = { hoy })
    }

    @Test
    fun parseaUnProductoReal() = runTest {
        val api = api(
            """
            {"code":"8480000100159","status":1,"product":{
              "product_name":"Leche entera",
              "image_url":"https://images.openfoodfacts.org/leche.jpg",
              "categories_tags":["en:dairies","en:milks"],
              "campo_desconocido":"se ignora"
            }}
            """.trimIndent(),
        )

        val alimento = api.obtenerProductoPorCodigo("8480000100159")

        assertEquals("Leche entera", alimento.nombre)
        assertEquals("8480000100159", alimento.codigoBarras)
        assertEquals(Categoria.LACTEOS, alimento.categoria)
        assertEquals("https://images.openfoodfacts.org/leche.jpg", alimento.imagenUrl)
        assertEquals(hoy, alimento.fechaRegistro)
        // Sin fecha real: hoy + vida útil de lácteos (10 días).
        assertEquals(LocalDate.parse("2026-11-23"), alimento.fechaCaducidad)
    }

    @Test
    fun usaLaFechaDeCaducidadSiViene() = runTest {
        val api = api(
            """{"status":1,"product":{"product_name":"Yogur","expiration_date":"2026-12-01"}}""",
        )

        val alimento = api.obtenerProductoPorCodigo("123")

        assertEquals(LocalDate.parse("2026-12-01"), alimento.fechaCaducidad)
    }

    @Test
    fun productoInexistenteLanzaExcepcion() = runTest {
        val api = api("""{"code":"123","status":0,"status_verbose":"product not found"}""")

        assertFailsWith<ProductoNoEncontradoException> { api.obtenerProductoPorCodigo("123") }
    }

    @Test
    fun http404LanzaProductoNoEncontrado() = runTest {
        val api = api("""{"status":0}""", HttpStatusCode.NotFound)

        assertFailsWith<ProductoNoEncontradoException> { api.obtenerProductoPorCodigo("123") }
    }

    @Test
    fun codigoNoNumericoSeRechaza() = runTest {
        val api = api("""{"status":1}""")

        assertFailsWith<IllegalArgumentException> { api.obtenerProductoPorCodigo("abc") }
    }
}
