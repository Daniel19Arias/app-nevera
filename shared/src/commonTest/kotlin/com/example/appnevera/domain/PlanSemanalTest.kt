package com.example.appnevera.domain

import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.recetas.CATALOGO_RECETAS
import com.example.appnevera.domain.recetas.faltantesDelPlan
import com.example.appnevera.domain.recetas.planNormalizado
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlanSemanalTest {
    private val hoy = LocalDate.parse("2026-11-23")

    @Test fun normalizaDiasYNombres() {
        assertEquals(mapOf(1 to "Tortilla"), planNormalizado(mapOf(1 to " Tortilla ", 0 to "x", 8 to "y", 3 to "  ")))
    }

    @Test fun faltantesSinRepetirYDescontandoLoQueHay() {
        val huevos = Alimento("h", "Huevos", "", fechaCaducidad = LocalDate.parse("2026-12-01"), fechaRegistro = hoy)
        val plan = mapOf(1 to "Tortilla de patatas", 3 to "Tortilla de patatas", 5 to "Revuelto de jamón", 6 to "Receta borrada")
        val faltan = faltantesDelPlan(plan, CATALOGO_RECETAS, listOf(huevos), hoy)
        assertTrue("Patatas" in faltan && "Jamón" in faltan)
        assertTrue("Huevos" !in faltan)
        assertEquals(faltan.size, faltan.toSet().size)
    }

    @Test fun planVacioNoFalta() {
        assertTrue(faltantesDelPlan(emptyMap(), CATALOGO_RECETAS, emptyList(), hoy).isEmpty())
    }
}
