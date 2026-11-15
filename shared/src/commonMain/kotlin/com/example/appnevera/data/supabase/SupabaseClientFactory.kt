package com.example.appnevera.data.supabase

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/** Datos de conexión a tu proyecto de Supabase (Project Settings > API). */
data class SupabaseConfig(val url: String, val clave: String) {
    companion object {
        /** Devuelve la configuración, o null si falta la URL o la clave (modo demostración). */
        fun desdeCampos(url: String, clave: String): SupabaseConfig? {
            val u = url.trim()
            val k = clave.trim()
            return if (u.startsWith("http") && k.isNotEmpty()) SupabaseConfig(u, k) else null
        }
    }
}

internal val jsonSupabase = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    encodeDefaults = true
}

/**
 * Cliente HTTP para la API REST de Supabase (PostgREST).
 * [engine] solo se usa en los tests para simular el servidor.
 */
fun crearSupabaseClient(config: SupabaseConfig, engine: HttpClientEngine? = null): HttpClient {
    val bloque: HttpClientConfig<*>.() -> Unit = {
        expectSuccess = true
        install(ContentNegotiation) { json(jsonSupabase) }
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            requestTimeoutMillis = 20_000
        }
        defaultRequest {
            url(config.url.trimEnd('/') + "/rest/v1/")
            header("apikey", config.clave)
            // Las claves antiguas (anon) son JWT y también van como Bearer;
            // las nuevas (sb_publishable_...) solo se envían en "apikey".
            if (config.clave.startsWith("eyJ")) {
                header(HttpHeaders.Authorization, "Bearer ${config.clave}")
            }
        }
    }
    return if (engine != null) HttpClient(engine, bloque) else HttpClient(bloque)
}
