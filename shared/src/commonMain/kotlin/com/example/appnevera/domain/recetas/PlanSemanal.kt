package com.example.appnevera.domain.recetas

import com.example.appnevera.domain.model.Alimento
import kotlinx.datetime.LocalDate

val DIAS_SEMANA = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")

/** Deja solo días válidos (1 = lunes … 7 = domingo) con nombre de receta no vacío. */
fun planNormalizado(plan: Map<Int, String>): Map<Int, String> =
    plan.filterKeys { it in 1..7 }.mapValues { it.value.trim().take(60) }.filterValues { it.isNotEmpty() }

/**
 * Ingredientes que faltan para las recetas planificadas, sin repetir (ya descontado lo que hay en la
 * nevera). Las recetas que ya no existen (p. ej. una propia eliminada) se ignoran.
 */
fun faltantesDelPlan(
    plan: Map<Int, String>,
    recetas: List<Receta>,
    alimentos: List<Alimento>,
    hoy: LocalDate,
): List<String> =
    plan.values.distinct()
        .mapNotNull { nombre -> recetas.firstOrNull { it.nombre == nombre } }
        .flatMap { evaluarReceta(it, alimentos, hoy).faltan.map { ing -> ing.texto } }
        .distinct()
