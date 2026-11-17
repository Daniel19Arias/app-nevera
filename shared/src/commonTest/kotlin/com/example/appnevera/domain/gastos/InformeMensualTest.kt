package com.example.appnevera.domain.gastos

import com.example.appnevera.domain.model.Gasto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

class InformeMensualTest {

    private fun gasto(fecha: String, total: Double) = Gasto(fecha + total, LocalDate.parse(fecha), total)

    private val gastos = listOf(
        gasto("2026-10-03", 40.10),
        gasto("2026-10-28", 10.20),
        gasto("2026-11-05", 52.59),
        gasto("2026-11-17", 23.75),
        gasto("2025-11-17", 99.99),
    )

    @Test
    fun sumaSoloElMesYAnioPedidos() {
        val r = gastos.resumenDe(2026, 11)
        assertEquals(76.34, r.total)
        assertEquals(2, r.compras)
        assertEquals("noviembre", r.nombreMes)
    }

    @Test
    fun mesSinGastosEsCero() {
        val r = gastos.resumenDe(2026, 12)
        assertEquals(0.0, r.total)
        assertEquals(0, r.compras)
    }

    @Test
    fun mesesAnteriorYSiguienteCruzanDeAnio() {
        assertEquals(2025 to 12, mesAnterior(2026, 1))
        assertEquals(2026 to 10, mesAnterior(2026, 11))
        assertEquals(2027 to 1, mesSiguiente(2026, 12))
    }

    @Test
    fun formateaEurosConComaYDosDecimales() {
        assertEquals("52,59 €", formatearEuros(52.59))
        assertEquals("3,05 €", formatearEuros(3.05))
        assertEquals("0,00 €", formatearEuros(0.0))
        assertEquals("23,00 €", formatearEuros(23.0))
    }

    @Test
    fun variacionRespectoAlMesAnterior() {
        val oct = gastos.resumenDe(2026, 10) // 50,30
        val nov = gastos.resumenDe(2026, 11) // 76,34
        assertEquals("+52 %", variacionRespecto(nov, oct))
        assertEquals("-34 %", variacionRespecto(oct, nov))
        assertNull(variacionRespecto(oct, gastos.resumenDe(2026, 9)))
    }
}
