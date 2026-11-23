package com.example.appnevera.data.supabase

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable

@Serializable
private data class Fila(val id: Int)

class PaginacionTest {
    private val config = SupabaseConfig("https://demo.supabase.co/", "sb_publishable_clave")
    private val json = headersOf(HttpHeaders.ContentType, "application/json")

    /** Simula una tabla de [total] filas que devuelve como mucho 1000 por petición. */
    private fun motor(total: Int, peticiones: MutableList<Int>) = MockEngine { req ->
        val limite = req.url.parameters["limit"]!!.toInt()
        val desde = req.url.parameters["offset"]!!.toInt()
        peticiones += desde
        val ids = (desde until minOf(total, desde + limite)).joinToString(",") { """{"id":$it}""" }
        respond("[$ids]", headers = json)
    }

    @Test
    fun leeTodasLasFilasPasandoDeMil() = runTest {
        val peticiones = mutableListOf<Int>()
        val cliente = crearSupabaseClient(config, motor(2500, peticiones))
        val filas: List<Fila> = cliente.leerTodo("x", "id", "id.asc")
        assertEquals(2500, filas.size)
        assertEquals((0 until 2500).toList(), filas.map { it.id })
        assertEquals(listOf(0, 1000, 2000), peticiones)
    }

    @Test
    fun conMenosDeUnaPaginaHaceUnaSolaPeticion() = runTest {
        val peticiones = mutableListOf<Int>()
        val cliente = crearSupabaseClient(config, motor(3, peticiones))
        val filas: List<Fila> = cliente.leerTodo("x", "id", "id.asc")
        assertEquals(3, filas.size)
        assertEquals(listOf(0), peticiones)
    }

    @Test
    fun conUnaPaginaExactaPideUnaMasParaComprobarElFinal() = runTest {
        val peticiones = mutableListOf<Int>()
        val cliente = crearSupabaseClient(config, motor(1000, peticiones))
        val filas: List<Fila> = cliente.leerTodo("x", "id", "id.asc")
        assertEquals(1000, filas.size)
        assertEquals(listOf(0, 1000), peticiones)
    }
}
