package com.example.appnevera.domain.gastos

import com.example.appnevera.domain.model.LineaCompra
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class PreciosSubidaTest {

    private val hoy = LocalDate.parse("2026-11-21")
    private fun l(fecha: String, nombre: String, uds: Int, importe: Double) =
        LineaCompra(LocalDate.parse(fecha), nombre, uds, importe)

    @Test
    fun avisaSiElPrecioPorUnidadSubeAlMenosUn10PorCiento() {
        val s = subidasDePrecio(listOf(l("2026-10-20", "Leche", 1, 1.00), l("2026-11-15", "LECHE", 2, 2.40)), hoy)
        assertEquals(1, s.size)
        assertEquals(1.0, s.single().anterior)
        assertEquals(1.2, s.single().actual)
        assertEquals(20, s.single().porcentaje)
    }

    @Test
    fun noAvisaSiSubePocoBajaOHayUnaSolaCompra() {
        val l1 = listOf(l("2026-10-20", "Pan", 1, 1.00), l("2026-11-15", "Pan", 1, 1.05))
        val l2 = listOf(l("2026-10-20", "Atún", 1, 2.00), l("2026-11-15", "Atún", 1, 1.50))
        val l3 = listOf(l("2026-11-15", "Queso", 1, 3.00))
        assertEquals(emptyList(), subidasDePrecio(l1 + l2 + l3, hoy))
    }

    @Test
    fun ignoraSubidasAntiguas() {
        val v = listOf(l("2026-01-10", "Arroz", 1, 1.00), l("2026-02-10", "Arroz", 1, 2.00))
        assertEquals(emptyList(), subidasDePrecio(v, hoy))
    }
}
