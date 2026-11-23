package com.example.appnevera.domain

import com.example.appnevera.domain.compra.seccionesDeCompra
import com.example.appnevera.domain.model.ItemCompra
import kotlin.test.Test
import kotlin.test.assertEquals

class ModoSuperTest {

    private fun i(id: String, nombre: String) = ItemCompra(id, nombre, "")

    @Test
    fun agrupaPorSeccionEnElOrdenDeLaTienda() {
        val s = seccionesDeCompra(
            listOf(i("1", "Leche"), i("2", "Manzanas"), i("3", "Pollo"), i("4", "Lechuga"), i("5", "Papel de cocina")),
        )
        assertEquals(listOf("Frutas", "Verduras", "Carnes", "Lácteos", "Otras cosas"), s.map { it.titulo })
    }

    @Test
    fun loNoReconocidoVaAlFinalYOrdenadoAlfabeticamente() {
        val s = seccionesDeCompra(listOf(i("1", "Sal"), i("2", "Detergente"), i("3", "Zumo de naranja")))
        assertEquals("Otras cosas", s.last().titulo)
        assertEquals(listOf("Detergente", "Sal"), s.last().items.map { it.nombre })
    }

    @Test
    fun sinPendientesNoHaySecciones() = assertEquals(emptyList(), seccionesDeCompra(emptyList()))
}
