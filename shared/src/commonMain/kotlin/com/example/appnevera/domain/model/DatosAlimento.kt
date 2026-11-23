package com.example.appnevera.domain.model

/** Lo que el usuario puede escribir de un alimento a mano: nombre, unidades y categoría. */
data class DatosAlimento(
    val nombre: String,
    val unidades: Int,
    val categoria: Categoria,
)

/** Nombre sin espacios sobrantes ni dobles, y de longitud razonable. Vacío si no hay nada útil. */
fun limpiarNombre(texto: String): String = texto.trim().replace(Regex("\\s+"), " ").take(60)
