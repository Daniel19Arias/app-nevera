package com.example.appnevera.data.supabase

import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.ItemCompra
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

class SupabaseRepositoriosTest {

    private val config = SupabaseConfig("https://demo.supabase.co/", "sb_publishable_clave")
    private val json = headersOf(HttpHeaders.ContentType, "application/json")

    private fun motor(cuerpo: String = "[]", estado: HttpStatusCode = HttpStatusCode.OK) =
        MockEngine { respond(cuerpo, estado, json) }

    private fun HttpRequestData.cuerpoTexto() = (body as TextContent).text

    private val leche = Alimento(
        id = "11111111-1111-1111-1111-111111111111",
        nombre = "Leche",
        codigoBarras = "123",
        categoria = Categoria.LACTEOS,
        fechaCaducidad = LocalDate.parse("2026-11-20"),
        fechaRegistro = LocalDate.parse("2026-11-13"),
        imagenUrl = null,
        cantidad = "2 uds",
    )

    @Test
    fun refrescarLeeLasFilasYLasOrdenaPorCaducidad() = runTest {
        val motor = motor(
            """
            [
              {"id":"a","nombre":"Yogur","codigo_barras":"","categoria":"LACTEOS",
               "fecha_caducidad":"2026-12-01","fecha_registro":"2026-11-13","imagen_url":null,
               "cantidad":"4 uds","created_at":"2026-11-13T10:00:00Z"},
              {"id":"b","nombre":"Pollo","codigo_barras":"9","categoria":"CARNE",
               "fecha_caducidad":"2026-11-14","fecha_registro":"2026-11-13","cantidad":"1 bandeja"}
            ]
            """.trimIndent(),
        )
        val repo = InventarioRepositorySupabase(crearSupabaseClient(config, motor))

        repo.refrescar()

        assertEquals(listOf("Pollo", "Yogur"), repo.observarInventario().first().map { it.nombre })
        val peticion = motor.requestHistory.single()
        assertEquals(HttpMethod.Get, peticion.method)
        assertEquals("/rest/v1/alimentos", peticion.url.encodedPath)
        assertEquals("*", peticion.url.parameters["select"])
        assertEquals("sb_publishable_clave", peticion.headers["apikey"])
    }

    @Test
    fun laClavePublishableNoSeEnviaComoBearer() = runTest {
        val motor = motor()
        InventarioRepositorySupabase(crearSupabaseClient(config, motor)).refrescar()

        assertNull(motor.requestHistory.single().headers[HttpHeaders.Authorization])
    }

    @Test
    fun laClaveAnonJwtSeEnviaTambienComoBearer() = runTest {
        val motor = motor()
        val configJwt = SupabaseConfig("https://demo.supabase.co", "eyJhbGciOi.payload.firma")
        InventarioRepositorySupabase(crearSupabaseClient(configJwt, motor)).refrescar()

        assertEquals("Bearer eyJhbGciOi.payload.firma", motor.requestHistory.single().headers[HttpHeaders.Authorization])
    }

    @Test
    fun anadirEnviaElAlimentoEnSnakeCaseYLoGuardaEnLaCopiaLocal() = runTest {
        val motor = motor(cuerpo = "", estado = HttpStatusCode.Created)
        val repo = InventarioRepositorySupabase(crearSupabaseClient(config, motor))

        repo.anadir(leche)

        val peticion = motor.requestHistory.single()
        assertEquals(HttpMethod.Post, peticion.method)
        assertEquals("return=minimal", peticion.headers["Prefer"])
        val cuerpo = peticion.cuerpoTexto()
        assertTrue("\"codigo_barras\":\"123\"" in cuerpo, cuerpo)
        assertTrue("\"fecha_caducidad\":\"2026-11-20\"" in cuerpo, cuerpo)
        assertTrue("\"categoria\":\"LACTEOS\"" in cuerpo, cuerpo)
        assertEquals(listOf("Leche"), repo.observarInventario().first().map { it.nombre })
    }

    @Test
    fun eliminarBorraPorIdYQuitaDeLaCopiaLocal() = runTest {
        val motor = motor(cuerpo = "", estado = HttpStatusCode.NoContent)
        val repo = InventarioRepositorySupabase(crearSupabaseClient(config, motor))
        repo.anadir(leche)

        repo.eliminar(leche.id)

        val peticion = motor.requestHistory.last()
        assertEquals(HttpMethod.Delete, peticion.method)
        assertEquals("eq.${leche.id}", peticion.url.parameters["id"])
        assertEquals(emptyList(), repo.observarInventario().first())
    }

    @Test
    fun siElServidorFallaNoCambiaLaCopiaLocal() = runTest {
        val motor = MockEngine { respondError(HttpStatusCode.InternalServerError) }
        val repo = InventarioRepositorySupabase(crearSupabaseClient(config, motor))

        assertFailsWith<Exception> { repo.anadir(leche) }

        assertEquals(emptyList(), repo.observarInventario().first())
    }

    @Test
    fun alternarMarcadoEnviaSoloElCampoMarcado() = runTest {
        val motor = MockEngine { peticion ->
            if (peticion.method == HttpMethod.Get) {
                respond("""[{"id":"x","nombre":"Pan","nota":"Quedan 0","marcado":false}]""", HttpStatusCode.OK, json)
            } else {
                respond("", HttpStatusCode.NoContent)
            }
        }
        val repo = CompraRepositorySupabase(crearSupabaseClient(config, motor))
        repo.refrescar()

        repo.alternarMarcado("x")

        val peticion = motor.requestHistory.last()
        assertEquals(HttpMethod.Patch, peticion.method)
        assertEquals("/rest/v1/lista_compra", peticion.url.encodedPath)
        assertEquals("eq.x", peticion.url.parameters["id"])
        assertEquals("""{"marcado":true}""", peticion.cuerpoTexto())
        assertTrue(repo.observar().first().single().marcado)
    }

    @Test
    fun anadirALaCompraGuardaLaFila() = runTest {
        val motor = motor(cuerpo = "", estado = HttpStatusCode.Created)
        val repo = CompraRepositorySupabase(crearSupabaseClient(config, motor))

        repo.anadir(ItemCompra("z", "Huevos", "Se acabaron ayer"))

        assertTrue("\"nombre\":\"Huevos\"" in motor.requestHistory.single().cuerpoTexto())
        assertEquals(listOf("Huevos"), repo.observar().first().map { it.nombre })
    }

    @Test
    fun configuracionSoloExisteConUrlYClave() {
        assertNull(SupabaseConfig.desdeCampos("", ""))
        assertNull(SupabaseConfig.desdeCampos("https://x.supabase.co", ""))
        assertNull(SupabaseConfig.desdeCampos("", "clave"))
        assertNotNull(SupabaseConfig.desdeCampos("https://x.supabase.co", "clave"))
    }

    @Test
    fun configuracionRechazaHttpSinCifrar() {
        assertNull(SupabaseConfig.desdeCampos("http://x.supabase.co", "clave"))
    }
}
