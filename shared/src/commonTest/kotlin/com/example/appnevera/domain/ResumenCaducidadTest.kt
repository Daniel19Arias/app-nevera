package com.example.appnevera.domain

import com.example.appnevera.domain.model.Alimento
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class ResumenCaducidadTest {
    private val hoy = LocalDate.parse("2026-11-23")
    private fun a(n: String, f: String) = Alimento(n, n, "", fechaCaducidad = LocalDate.parse(f), fechaRegistro = hoy)

    @Test fun sinNadaProximo() {
        assertEquals("Nada caduca en los próximos 3 días", resumenCaducidad(listOf(a("Arroz", "2027-01-01")), hoy))
    }

    @Test fun ordenaYEtiquetaLosDias() {
        val r = resumenCaducidad(listOf(a("Leche", "2026-11-26"), a("Pollo", "2026-11-22"), a("Yogur", "2026-11-23"), a("Pan", "2026-11-24")), hoy)
        assertEquals("• Pollo: caducado\n• Yogur: hoy\n• Pan: mañana\n• Leche: en 3 días", r)
    }

    @Test fun resumeElResto() {
        val lista = (1..6).map { a("P$it", "2026-11-24") }
        assertEquals("+ 2 más", resumenCaducidad(lista, hoy).lines().last())
    }
}
