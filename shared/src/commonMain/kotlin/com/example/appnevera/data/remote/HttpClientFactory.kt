package com.example.appnevera.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.UserAgent
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

internal val jsonOpenFoodFacts = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
}

/**
 * Crea el cliente HTTP. Ktor elige el motor según la plataforma:
 * OkHttp en Android y Darwin en iOS (ver dependencias de shared/build.gradle.kts).
 */
fun crearHttpClient(): HttpClient = HttpClient {
    install(ContentNegotiation) {
        json(jsonOpenFoodFacts)
    }
    install(HttpTimeout) {
        connectTimeoutMillis = 10_000
        requestTimeoutMillis = 15_000
    }
    // Open Food Facts pide identificar a las apps clientes.
    install(UserAgent) {
        agent = "AppNevera/1.0"
    }
}
