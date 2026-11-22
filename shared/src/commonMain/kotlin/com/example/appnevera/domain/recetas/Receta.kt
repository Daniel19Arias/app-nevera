package com.example.appnevera.domain.recetas

import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.claveUbicacion
import com.example.appnevera.domain.model.diasRestantes
import kotlinx.datetime.LocalDate

/**
 * Un ingrediente de receta. [claves] son palabras sin tildes y en mayúsculas que lo identifican
 * en el nombre de un alimento ("HUEVO" encaja con "Huevos camperos"). Los [basico] (sal, aceite,
 * agua...) se dan por supuestos: no cuentan para saber qué tienes ni qué te falta.
 */
data class Ingrediente(
    val texto: String,
    val claves: List<String>,
    val basico: Boolean = false,
    /** Mejora la receta si lo tienes, pero no se echa en falta. */
    val opcional: Boolean = false,
)

data class Receta(
    val nombre: String,
    val minutos: Int,
    val ingredientes: List<Ingrediente>,
    val pasos: List<String>,
)

/** Receta propuesta con lo que ya tienes. */
data class RecetaSugerida(
    val receta: Receta,
    /** Alimentos de la nevera que se usan; los que caducan antes, primero. */
    val usa: List<Alimento>,
    /** Cuántos de [usa] caducan en [DIAS_URGENTE] días o antes. */
    val urgentes: Int,
    /** Ingredientes (no básicos) que no tienes. */
    val faltan: List<Ingrediente>,
)

const val DIAS_URGENTE = 3
const val MAX_RECETAS = 12

/** ¿El nombre del alimento contiene la palabra [clave] (también en plural)? */
internal fun nombreContiene(nombre: String, clave: String): Boolean =
    claveUbicacion(nombre).split(' ').any { p ->
        p == clave || p == clave + "S" || p == clave + "ES" || (clave.length >= 6 && p.startsWith(clave))
    }

/**
 * Recetas que puedes hacer con lo que tienes, priorizando las que gastan lo que caduca antes.
 * Solo salen las que usan algo que caduca pronto o las que no te falta nada para hacerlas.
 * Primero las que aprovechan más alimentos urgentes; a igualdad, las que menos te falten.
 */
fun sugerirRecetas(
    recetas: List<Receta>,
    alimentos: List<Alimento>,
    hoy: LocalDate,
): List<RecetaSugerida> =
    recetas.mapNotNull { receta ->
        val propios = receta.ingredientes.filterNot { it.basico }
        val usa = mutableListOf<Alimento>()
        val faltan = mutableListOf<Ingrediente>()
        for (ing in propios) {
            val encontrado = alimentos
                .filter { a -> ing.claves.any { nombreContiene(a.nombre, it) } }
                .minByOrNull { it.fechaCaducidad }
            if (encontrado == null) { if (!ing.opcional) faltan += ing } else if (encontrado !in usa) usa += encontrado
        }
        if (usa.isEmpty()) return@mapNotNull null
        val urgentes = usa.count { it.diasRestantes(hoy) <= DIAS_URGENTE }
        if (urgentes == 0 && faltan.isNotEmpty()) return@mapNotNull null
        RecetaSugerida(receta, usa.sortedBy { it.fechaCaducidad }, urgentes, faltan)
    }
        .sortedWith(compareByDescending<RecetaSugerida> { it.urgentes }.thenBy { it.faltan.size }.thenBy { it.receta.minutos })
        .take(MAX_RECETAS)
