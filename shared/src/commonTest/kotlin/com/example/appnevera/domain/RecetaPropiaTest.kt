package com.example.appnevera.domain

import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.recetas.aReceta
import com.example.appnevera.domain.recetas.evaluarReceta
import com.example.appnevera.domain.recetas.recetaPropiaDeFormulario
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecetaPropiaTest {
    private val hoy = LocalDate.parse("2026-11-23")
    private fun alimento(n: String) = Alimento("i-$n", n, "", fechaCaducidad = hoy.let { LocalDate.parse("2026-11-25") }, fechaRegistro = hoy)

    @Test fun elFormularioSeLimpia() {
        val r = recetaPropiaDeFormulario(" Tostada ", "7", "Pan\n\n  2 huevos \n", "Tuesta\nSirve")!!
        assertEquals("Tostada", r.nombre)
        assertEquals(7, r.minutos)
        assertEquals(listOf("Pan", "2 huevos"), r.ingredientes)
        assertEquals(2, r.pasos.size)
    }

    @Test fun sinNombreIngredientesOPasosNoSeGuarda() {
        assertNull(recetaPropiaDeFormulario("", "5", "pan", "tuesta"))
        assertNull(recetaPropiaDeFormulario("x", "5", "", "tuesta"))
        assertNull(recetaPropiaDeFormulario("x", "5", "pan", "  "))
    }

    @Test fun minutosInvalidosPorDefecto() {
        assertEquals(30, recetaPropiaDeFormulario("x", "", "pan", "a")!!.minutos)
        assertEquals(600, recetaPropiaDeFormulario("x", "9999", "pan", "a")!!.minutos)
    }

    @Test fun losIngredientesEncajanConLaNeveraEnSingularYPlural() {
        val receta = recetaPropiaDeFormulario("Tortilla", "10", "2 Huevos\n300 g de patatas", "Bate y cuaja")!!.aReceta()
        val sug = evaluarReceta(receta, listOf(alimento("Huevo"), alimento("Patatas")), hoy)
        assertEquals(2, sug.usa.size)
        assertTrue(sug.faltan.isEmpty())
        val falta = evaluarReceta(receta, listOf(alimento("Huevos camperos")), hoy)
        assertEquals(1, falta.usa.size)
        assertEquals("300 g de patatas", falta.faltan.single().texto)
        assertNotNull(falta)
    }
}
