package com.example.appnevera.data.supabase

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Sesión de un usuario autenticado. [expiraEn] es un instante en segundos Unix. */
data class SesionUsuario(
    val accessToken: String,
    val refreshToken: String,
    val expiraEn: Long,
    val email: String,
)

/** Dónde se guarda la sesión entre aperturas de la app (cada plataforma aporta la suya). */
interface AlmacenSesion {
    fun leer(): SesionUsuario?
    fun guardar(sesion: SesionUsuario)
    fun borrar()
}

/** Sin persistencia: hay que iniciar sesión en cada arranque. */
class AlmacenSesionEnMemoria : AlmacenSesion {
    private var actual: SesionUsuario? = null
    override fun leer() = actual
    override fun guardar(sesion: SesionUsuario) { actual = sesion }
    override fun borrar() { actual = null }
}

class CredencialesInvalidasException : Exception("Email o contraseña incorrectos")

@Serializable
private class RespuestaToken(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("expires_in") val expiresIn: Long = 3600,
    val user: UsuarioAuth? = null,
)

@Serializable
private class UsuarioAuth(val email: String? = null)

@OptIn(ExperimentalTime::class)
internal fun ahoraEnSegundos(): Long = Clock.System.now().epochSeconds

/**
 * Login con email y contraseña contra Supabase Auth (GoTrue). La contraseña solo viaja
 * por HTTPS hasta Supabase; la app guarda únicamente los tokens, nunca la contraseña.
 */
class AuthSupabase(
    config: SupabaseConfig,
    private val almacen: AlmacenSesion = AlmacenSesionEnMemoria(),
    engine: HttpClientEngine? = null,
    private val ahora: () -> Long = ::ahoraEnSegundos,
) {
    private val cliente = crearClienteAuth(config, engine)
    private val mutex = Mutex()
    private val estado = MutableStateFlow(almacen.leer())

    /** Sesión actual; null si no hay usuario autenticado (o si caducó y no se pudo renovar). */
    val sesion: StateFlow<SesionUsuario?> = estado

    suspend fun iniciarSesion(email: String, contrasena: String) {
        val correo = email.trim()
        val r = cliente.post("token") {
            parameter("grant_type", "password")
            contentType(ContentType.Application.Json)
            setBody(mapOf("email" to correo, "password" to contrasena))
        }
        when {
            r.status.value == 400 || r.status.value == 401 -> throw CredencialesInvalidasException()
            !r.status.isSuccess() -> throw IllegalStateException("Auth ${r.status.value}")
        }
        guardar(r.body<RespuestaToken>().aSesion(correo))
    }

    /** Token válido para llamar a la API; lo renueva si está a punto de caducar. */
    suspend fun tokenActual(): String? = mutex.withLock {
        val s = estado.value ?: return null
        if (s.expiraEn - ahora() > MARGEN_SEGUNDOS) s.accessToken else renovar(s)
    }

    suspend fun cerrarSesion() {
        val s = estado.value
        if (s != null) {
            try {
                cliente.post("logout") { header(HttpHeaders.Authorization, "Bearer ${s.accessToken}") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Sin red: igualmente se borra la sesión local.
            }
        }
        borrarLocal()
    }

    private suspend fun renovar(s: SesionUsuario): String? {
        val r = try {
            cliente.post("token") {
                parameter("grant_type", "refresh_token")
                contentType(ContentType.Application.Json)
                setBody(mapOf("refresh_token" to s.refreshToken))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return s.accessToken // sin conexión: se prueba con el token actual
        }
        return when {
            r.status.isSuccess() -> r.body<RespuestaToken>().aSesion(s.email).also { guardar(it) }.accessToken
            r.status.value in 400..403 -> { borrarLocal(); null } // sesión revocada o caducada
            else -> s.accessToken
        }
    }

    private fun RespuestaToken.aSesion(correo: String) = SesionUsuario(
        accessToken = accessToken,
        refreshToken = refreshToken,
        expiraEn = ahora() + expiresIn,
        email = user?.email ?: correo,
    )

    private fun guardar(s: SesionUsuario) {
        almacen.guardar(s)
        estado.value = s
    }

    private fun borrarLocal() {
        almacen.borrar()
        estado.value = null
    }

    private companion object {
        const val MARGEN_SEGUNDOS = 60L
    }
}

private fun crearClienteAuth(config: SupabaseConfig, engine: HttpClientEngine?): HttpClient {
    val bloque: io.ktor.client.HttpClientConfig<*>.() -> Unit = {
        expectSuccess = false
        install(ContentNegotiation) { json(jsonSupabase) }
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            requestTimeoutMillis = 20_000
        }
        defaultRequest {
            url(config.url.trimEnd('/') + "/auth/v1/")
            header("apikey", config.clave)
        }
    }
    return if (engine != null) HttpClient(engine, bloque) else HttpClient(bloque)
}
