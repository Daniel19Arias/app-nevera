package com.example.appnevera.data.supabase

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

class AuthSupabaseTest {

    private val config = SupabaseConfig("https://x.supabase.co", "clave")
    private val json = headersOf(HttpHeaders.ContentType, "application/json")

    private fun token(acceso: String, refresco: String, expira: Long = 3600) =
        """{"access_token":"$acceso","refresh_token":"$refresco","expires_in":$expira,"user":{"email":"yo@x.com"}}"""

    @Test
    fun loginCorrectoGuardaLaSesion() = runTest {
        val motor = MockEngine { respond(token("a1", "r1"), HttpStatusCode.OK, json) }
        val almacen = AlmacenSesionEnMemoria()
        val auth = AuthSupabase(config, almacen, motor, ahora = { 1000L })

        auth.iniciarSesion(" yo@x.com ", "secreta")

        val peticion = motor.requestHistory.single()
        assertEquals("/auth/v1/token", peticion.url.encodedPath)
        assertEquals("password", peticion.url.parameters["grant_type"])
        assertEquals("a1", auth.sesion.value?.accessToken)
        assertEquals(4600L, auth.sesion.value?.expiraEn)
        assertNotNull(almacen.leer())
    }

    @Test
    fun credencialesMalasLanzanExcepcionYNoGuardanNada() = runTest {
        val motor = MockEngine { respond("""{"error":"invalid_grant"}""", HttpStatusCode.BadRequest, json) }
        val auth = AuthSupabase(config, AlmacenSesionEnMemoria(), motor)

        assertFailsWith<CredencialesInvalidasException> { auth.iniciarSesion("yo@x.com", "mala") }
        assertNull(auth.sesion.value)
    }

    @Test
    fun tokenCaducadoSeRenuevaConElRefreshToken() = runTest {
        var ahora = 1000L
        val motor = MockEngine { respond(token("a2", "r2"), HttpStatusCode.OK, json) }
        val almacen = AlmacenSesionEnMemoria().apply { guardar(SesionUsuario("a1", "r1", 1030L, "yo@x.com")) }
        val auth = AuthSupabase(config, almacen, motor, ahora = { ahora })

        assertEquals("a2", auth.tokenActual()) // quedan 30 s: se renueva
        assertEquals("refresh_token", motor.requestHistory.single().url.parameters["grant_type"])
        assertEquals("r2", almacen.leer()?.refreshToken)
    }

    @Test
    fun refreshRechazadoCierraLaSesion() = runTest {
        val motor = MockEngine { respond("""{"error":"invalid_grant"}""", HttpStatusCode.BadRequest, json) }
        val almacen = AlmacenSesionEnMemoria().apply { guardar(SesionUsuario("a1", "r1", 0L, "yo@x.com")) }
        val auth = AuthSupabase(config, almacen, motor, ahora = { 1000L })

        assertNull(auth.tokenActual())
        assertNull(auth.sesion.value)
        assertNull(almacen.leer())
    }

    @Test
    fun cerrarSesionBorraLaSesionLocal() = runTest {
        val motor = MockEngine { respond("", HttpStatusCode.NoContent) }
        val almacen = AlmacenSesionEnMemoria().apply { guardar(SesionUsuario("a1", "r1", 9999L, "yo@x.com")) }
        val auth = AuthSupabase(config, almacen, motor, ahora = { 1000L })

        auth.cerrarSesion()

        assertNull(auth.sesion.value)
        assertNull(almacen.leer())
    }
}
