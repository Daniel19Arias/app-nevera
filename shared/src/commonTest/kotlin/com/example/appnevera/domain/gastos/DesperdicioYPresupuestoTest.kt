package com.example.appnevera.domain.gastos

import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.Retirada
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

class DesperdicioYPresupuestoTest {

    private fun retirada(fecha: String, unidades: Int, consumida: Boolean) =
        Retirada("r", LocalDate.parse(fecha), "Leche", Categoria.OTROS, unidades, consumida)

    @Test
    fun cuentaUnidadesConsumidasYTiradasSoloDelMes() {
        val lista = listOf(
            retirada("2026-11-02", 3, consumida = true),
            retirada("2026-11-10", 1, consumida = false),
            retirada("2026-10-30", 5, consumida = false), // otro mes
        )
        val r = lista.resumenRetiradasDe(2026, 11)
        assertEquals(3, r.consumidas)
        assertEquals(1, r.tiradas)
        assertEquals(25, r.porcentajeTirado)
    }

    @Test
    fun sinDatosNoHayPorcentaje() =
        assertNull(emptyList<Retirada>().resumenRetiradasDe(2026, 11).porcentajeTirado)

    @Test
    fun estadoDelPresupuesto() {
        assertEquals(EstadoPresupuesto.DENTRO, estadoPresupuesto(79.0, 100.0))
        assertEquals(EstadoPresupuesto.CERCA, estadoPresupuesto(80.0, 100.0))
        assertEquals(EstadoPresupuesto.CERCA, estadoPresupuesto(100.0, 100.0))
        assertEquals(EstadoPresupuesto.SUPERADO, estadoPresupuesto(100.01, 100.0))
    }
}
