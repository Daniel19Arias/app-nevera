package com.example.appnevera.data.supabase

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter

private const val TAMANO_PAGINA = 1000
private const val MAX_PAGINAS = 100

/**
 * Lee TODAS las filas de [tabla]: Supabase devuelve como mucho 1000 por petición, así que se pide
 * por páginas hasta que llega una incompleta. [orden] debe ser estable (acabar en `id`) para que
 * no se repitan ni se salten filas entre páginas.
 */
internal suspend inline fun <reified T> HttpClient.leerTodo(
    tabla: String,
    select: String,
    orden: String,
): List<T> {
    val todas = ArrayList<T>()
    for (pagina in 0 until MAX_PAGINAS) {
        val trozo: List<T> = get(tabla) {
            parameter("select", select)
            parameter("order", orden)
            parameter("limit", TAMANO_PAGINA)
            parameter("offset", pagina * TAMANO_PAGINA)
        }.body()
        todas += trozo
        if (trozo.size < TAMANO_PAGINA) break
    }
    return todas
}
