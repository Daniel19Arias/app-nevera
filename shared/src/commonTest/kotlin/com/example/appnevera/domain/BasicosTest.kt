package com.example.appnevera.domain

import com.example.appnevera.domain.compra.sugerenciasDeCompra
import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.ItemCompra
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class BasicosTest {

    private val hoy = LocalDate.parse("2026-11-23")

    private fun alimento(nombre: String) =
        Alimento("id-$nombre", nombre, "", Categoria.OTROS, LocalDate.parse("2026-12-10"), hoy)

    @Test
    fun unBasicoQueNoTienesSeSugiereAntesQueNada() {
        val s = sugerenciasDeCompra(emptyList(), emptyList(), emptyList(), hoy, basicos = listOf("Leche", "Huevos"))
        assertEquals(listOf("Leche", "Huevos"), s.map { it.nombre })
        assertTrue(s.all { it.basico })
    }

    @Test
    fun noSeSugiereSiYaLoTienesAunqueElNombreSeaMasLargo() {
        val s = sugerenciasDeCompra(emptyList(), listOf(alimento("Leche entera 1 L")), emptyList(), hoy, basicos = listOf("Leche"))
        assertTrue(s.isEmpty())
    }

    @Test
    fun noSeSugiereSiYaEstaEnLaLista() {
        val s = sugerenciasDeCompra(emptyList(), emptyList(), listOf(ItemCompra("1", "huevos", "")), hoy, basicos = listOf("Huevos"))
        assertTrue(s.isEmpty())
    }

    @Test
    fun noSeDuplicaConLaSugerenciaPorFrecuencia() {
        val s = sugerenciasDeCompra(
            retiradas = listOf(
                com.example.appnevera.domain.model.Retirada("1", LocalDate.parse("2026-11-10"), "Leche", Categoria.LACTEOS, 1, true),
                com.example.appnevera.domain.model.Retirada("2", LocalDate.parse("2026-11-12"), "Leche", Categoria.LACTEOS, 1, true),
            ),
            alimentos = emptyList(), compra = emptyList(), hoy = hoy, basicos = listOf("Leche"),
        )
        assertEquals(1, s.size)
        assertTrue(s.single().basico)
    }
}
