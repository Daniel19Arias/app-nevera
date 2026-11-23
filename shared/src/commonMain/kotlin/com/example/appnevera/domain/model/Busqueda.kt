package com.example.appnevera.domain.model

/**
 * ¿El [nombre] coincide con lo escrito en el buscador? Sin mayúsculas ni tildes, y cada palabra
 * de [consulta] debe aparecer en alguna parte del nombre ("lec ent" encuentra "Leche entera").
 * Una consulta vacía coincide con todo.
 */
fun coincideBusqueda(nombre: String, consulta: String): Boolean {
    val palabras = claveUbicacion(consulta).split(' ').filter { it.isNotEmpty() }
    if (palabras.isEmpty()) return true
    val clave = claveUbicacion(nombre)
    return palabras.all { it in clave }
}

/** Primera palabra del nombre, sin tildes ni mayúsculas ("Leche entera 1 L" → "LECHE"); null si no hay. */
fun nucleoDeNombre(nombre: String): String? =
    claveUbicacion(nombre).split(' ').firstOrNull { it.isNotEmpty() }

/** ¿Dos núcleos son el mismo producto (también en singular/plural)? */
fun mismoNucleoDeNombre(a: String, b: String): Boolean =
    a == b || a == b + "S" || b == a + "S" || a == b + "ES" || b == a + "ES"
