package com.example.appnevera.domain.gastos

import com.example.appnevera.domain.model.LineaCompra
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class GastoPorCategoriaTest {

    private fun l(fecha: String, nombre: String, importe: Double) = LineaCompra(LocalDate.parse(fecha), nombre, 1, importe)

    @Test
    fun agrupaPorCategoriaDeMayorAMenorYCalculaPorcentajes() {
        val r = gastoPorCategoria(
            listOf(
                l("2026-11-02", "Manzanas", 3.0),
                l("2026-11-10", "Pollo", 6.0),
                l("2026-11-12", "Pera", 1.0),
                l("2026-11-12", "Papel de cocina", 2.0),
            ),
            2026, 11,
        )
        assertEquals(listOf("Carnes", "Frutas", "Otros"), r.map { it.nombre })
        assertEquals(listOf(50, 33, 17), r.map { it.porcentaje })
        assertEquals(4.0, r[1].importe)
    }

    @Test
    fun soloCuentaElMesPedidoEIgnoraImportesNoPositivos() {
        val r = gastoPorCategoria(
            listOf(l("2026-10-30", "Pollo", 9.0), l("2026-11-01", "Pollo", 0.0), l("2026-11-02", "Pollo", 4.0)),
            2026, 11,
        )
        assertEquals(1, r.size)
        assertEquals(4.0, r.single().importe)
    }

    @Test
    fun mesSinLineasDaListaVacia() = assertEquals(emptyList(), gastoPorCategoria(emptyList(), 2026, 11))
}
