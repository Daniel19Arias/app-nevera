package com.example.appnevera.domain.recetas

import com.example.appnevera.domain.model.claveUbicacion
import kotlinx.serialization.Serializable

/** Receta escrita por el usuario: ingredientes y pasos en texto libre, uno por línea. */
@Serializable
data class RecetaPropia(
    val nombre: String,
    val minutos: Int,
    val ingredientes: List<String>,
    val pasos: List<String>,
)

const val MAX_RECETAS_PROPIAS = 50
private val PALABRAS_VACIAS = setOf("DE", "DEL", "LA", "EL", "LOS", "LAS", "CON", "UN", "UNA", "UNOS", "UNAS", "Y", "O", "GR", "KG", "ML", "AL", "EN", "PARA")

/** Palabras que identifican un ingrediente escrito a mano ("2 Huevos camperos" → HUEVOS, HUEVO, CAMPEROS...). */
internal fun clavesDeIngrediente(texto: String): List<String> =
    claveUbicacion(texto).split(' ')
        .filter { it.length >= 3 && it !in PALABRAS_VACIAS && it.none { ch -> ch.isDigit() } }
        .flatMap { p ->
            buildList {
                add(p)
                if (p.endsWith("ES") && p.length > 4) add(p.dropLast(2))
                if (p.endsWith("S") && p.length > 3) add(p.dropLast(1))
            }
        }
        .distinct()

/** Convierte la receta escrita a mano en una [Receta] que se puede comparar con la nevera. */
fun RecetaPropia.aReceta(): Receta = Receta(
    nombre = nombre,
    minutos = minutos,
    ingredientes = ingredientes.map { Ingrediente(it, clavesDeIngrediente(it)) },
    pasos = pasos,
)

/** Limpia los textos del formulario: recorta, quita líneas vacías y acota tamaños. */
fun recetaPropiaDeFormulario(nombre: String, minutos: String, ingredientes: String, pasos: String): RecetaPropia? {
    fun lineas(t: String) = t.lines().map { it.trim().take(200) }.filter { it.isNotEmpty() }.take(40)
    val n = nombre.trim().take(60)
    val ings = lineas(ingredientes).filter { clavesDeIngrediente(it).isNotEmpty() }
    val ps = lineas(pasos)
    if (n.isEmpty() || ings.isEmpty() || ps.isEmpty()) return null
    val min = minutos.trim().toIntOrNull()?.coerceIn(1, 600) ?: 30
    return RecetaPropia(n, min, ings, ps)
}
