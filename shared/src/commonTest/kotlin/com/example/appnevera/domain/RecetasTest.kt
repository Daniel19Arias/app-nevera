package com.example.appnevera.domain

import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.recetas.CATALOGO_RECETAS
import com.example.appnevera.domain.recetas.Ingrediente
import com.example.appnevera.domain.recetas.Receta
import com.example.appnevera.domain.recetas.nombreContiene
import com.example.appnevera.domain.recetas.sugerirRecetas
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

class RecetasTest {

    private val hoy = LocalDate.parse("2026-11-22")

    private fun a(nombre: String, dias: Int) =
        Alimento("id-$nombre", nombre, "", Categoria.OTROS, hoy.plus(DatePeriod(days = dias)), hoy)

    private fun r(nombre: String, vararg ings: Ingrediente) = Receta(nombre, 10, ings.toList(), listOf("paso"))
    private fun ing(vararg c: String, opcional: Boolean = false) = Ingrediente(c.first(), c.toList(), opcional = opcional)

    @Test
    fun reconoceSingularPluralYTildes() {
        assertTrue(nombreContiene("Huevos camperos", "HUEVO"))
        assertTrue(nombreContiene("Tomates en rama", "TOMATE"))
        assertTrue(nombreContiene("Jamón cocido 150 g", "JAMON"))
        assertFalse(nombreContiene("Empanada", "PAN"))
    }

    @Test
    fun priorizaLoQueCaducaAntesYSoloSiHayUrgenciaOTodoDisponible() {
        val huevos = r("Huevos", ing("HUEVO"))
        val espinacas = r("Espinacas con huevo", ing("HUEVO"), ing("ESPINACA"))
        val sinUrgencia = r("Arroz con queso", ing("ARROZ"), ing("QUESO"))
        val sug = sugerirRecetas(
            listOf(sinUrgencia, huevos, espinacas),
            listOf(a("Huevos", 10), a("Espinacas baby", 0), a("Arroz", 100)),
            hoy,
        )
        // "Arroz con queso" no sale: no hay nada urgente y falta el queso
        assertEquals(listOf("Espinacas con huevo", "Huevos"), sug.map { it.receta.nombre })
        assertEquals(1, sug.first().urgentes)
    }

    @Test
    fun losOpcionalesYBasicosNoCuentanComoQueFalta() {
        val receta = r("Tortilla", ing("HUEVO"), ing("CEBOLLA", opcional = true), Ingrediente("Sal", emptyList(), basico = true))
        val s = sugerirRecetas(listOf(receta), listOf(a("Huevos", 1)), hoy).single()
        assertTrue(s.faltan.isEmpty())
    }

    @Test
    fun sinAlimentosNoHayRecetas() {
        assertTrue(sugerirRecetas(CATALOGO_RECETAS, emptyList(), hoy).isEmpty())
    }

    @Test
    fun elCatalogoNoTieneNombresRepetidosNiRecetasVacias() {
        assertEquals(CATALOGO_RECETAS.size, CATALOGO_RECETAS.map { it.nombre }.toSet().size)
        assertTrue(CATALOGO_RECETAS.all { it.pasos.isNotEmpty() && it.ingredientes.any { i -> !i.basico } })
    }

    @Test
    fun laFavoritaSaleAunqueNoTengasNadaYDiceQueTeFalta() {
        val tortilla = r("Tortilla", ing("HUEVO"), ing("PATATA"))
        val f = com.example.appnevera.domain.recetas.recetasFavoritas(listOf(tortilla, r("Otra", ing("ARROZ"))), listOf("Tortilla"), emptyList(), hoy)
        assertEquals(listOf("Tortilla"), f.map { it.receta.nombre })
        assertEquals(2, f.single().faltan.size)
        assertTrue(f.single().usa.isEmpty())
    }

    @Test
    fun lasFavoritasVanPrimeroLasQueMenosFalta() {
        val a = r("A", ing("HUEVO"), ing("PATATA"))
        val b = r("B", ing("HUEVO"))
        val f = com.example.appnevera.domain.recetas.recetasFavoritas(listOf(a, b), listOf("A", "B"), listOf(a("Huevos", 5)), hoy)
        assertEquals(listOf("B", "A"), f.map { it.receta.nombre })
    }
}
