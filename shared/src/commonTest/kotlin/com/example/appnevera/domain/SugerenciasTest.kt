package com.example.appnevera.domain

import com.example.appnevera.domain.compra.sugerenciasDeCompra
import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.ItemCompra
import com.example.appnevera.domain.model.Retirada
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class SugerenciasTest {

    private val hoy = LocalDate.parse("2026-11-21")
    private var n = 0

    private fun ret(nombre: String, fecha: String, consumida: Boolean = true) =
        Retirada("r${n++}", LocalDate.parse(fecha), nombre, Categoria.values().first(), 1, consumida)

    @Test
    fun sugiereLoConsumidoVariasVecesQueNoTienes() {
        val r = listOf(ret("Leche", "2026-11-01"), ret("LECHE", "2026-10-20"), ret("Yogur", "2026-11-01"))
        val s = sugerenciasDeCompra(r, emptyList(), emptyList(), hoy)
        assertEquals(listOf("Leche"), s.map { it.nombre })
        assertEquals(2, s.single().veces)
    }

    @Test
    fun noSugiereLoTiradoLoAntiguoNiLoQueYaEstaEnLista() {
        val r = listOf(
            ret("Pan", "2026-11-01", consumida = false), ret("Pan", "2026-11-02", consumida = false),
            ret("Queso", "2026-05-01"), ret("Queso", "2026-05-02"),
            ret("Leche", "2026-11-01"), ret("Leche", "2026-11-05"),
        )
        val lista = listOf(ItemCompra("1", "leche", ""))
        assertEquals(emptyList(), sugerenciasDeCompra(r, emptyList(), lista, hoy))
    }
}
