package com.example.appnevera.domain

import com.example.appnevera.domain.compra.seccionesDeCompra
import com.example.appnevera.domain.model.ItemCompra
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.plus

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

class AlimentoDeCompraTest {

    private val hoy = kotlinx.datetime.LocalDate.parse("2026-11-23")

    @Test
    fun laLecheEntraEnLaNeveraConLaVidaUtilDeSuCategoria() {
        val a = com.example.appnevera.domain.compra.alimentoDeCompra("Leche", hoy)
        assertEquals("Leche", a.nombre)
        assertEquals(com.example.appnevera.domain.model.Categoria.LACTEOS, a.categoria)
        assertEquals(com.example.appnevera.domain.model.Ubicacion.NEVERA, a.ubicacion)
        assertEquals(hoy.plus(kotlinx.datetime.DatePeriod(days = 10)), a.fechaCaducidad)
        assertEquals("1 ud", a.cantidad)
    }

    @Test
    fun elArrozVaALaDespensaConCaducidadLarga() {
        val a = com.example.appnevera.domain.compra.alimentoDeCompra("Arroz", hoy)
        assertEquals(com.example.appnevera.domain.model.Ubicacion.DESPENSA, a.ubicacion)
        assertEquals(true, a.fechaCaducidad >= hoy.plus(kotlinx.datetime.DatePeriod(days = 180)))
    }

    @Test
    fun loQueNoSeReconoceNoParecedComida() {
        assertEquals(false, com.example.appnevera.domain.compra.pareceComida("Papel de cocina"))
        assertEquals(true, com.example.appnevera.domain.compra.pareceComida("Pollo"))
    }
}
