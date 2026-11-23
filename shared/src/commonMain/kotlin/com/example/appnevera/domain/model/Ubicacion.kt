package com.example.appnevera.domain.model

import kotlinx.serialization.Serializable

/**
 * Dónde se guarda un alimento. [diasMinimos] es la vida útil mínima estimada allí: un producto en el
 * congelador o en la despensa no caduca en los días de su categoría "de nevera".
 */
@Serializable
enum class Ubicacion(val etiqueta: String, val diasMinimos: Int) {
    NEVERA("Nevera", 0),
    CONGELADOR("Congelador", 90),
    DESPENSA("Despensa", 180),
    ;

    /** Vida útil estimada de una [categoria] guardada aquí. Nunca acorta la de la categoría. */
    fun diasVidaUtil(categoria: Categoria): Int = maxOf(categoria.diasVidaUtil, diasMinimos)
}

// Secos y envasados que no necesitan frío. Las claves cortas (≤ 4 letras) deben coincidir con la palabra entera.
private val CLAVES_DESPENSA = listOf(
    "ARROZ", "PASTA", "MACARRON", "ESPAGUETI", "FIDEO", "LENTEJA", "GARBANZO", "ALUBIA", "LEGUMBRE",
    "HARINA", "AZUCAR", "ACEITE", "VINAGRE", "CEREAL", "GALLETA", "CONSERVA", "ATUN",
    "COUSCOUS", "QUINOA", "AVENA",
)

/**
 * Ubicación por defecto de un producto. Prudente: ante la duda, nevera.
 *  - Congelador: solo si ya es de la categoría Congelados (el nombre dice "congelado", "helado"…).
 *  - Despensa: secos y envasados de la lista; lo "fresco" (pasta fresca) se queda en la nevera.
 */
fun sugerirUbicacion(nombre: String, categoria: Categoria): Ubicacion {
    if (categoria == Categoria.CONGELADOS) return Ubicacion.CONGELADOR
    val palabras = claveUbicacion(nombre).split(' ').filter { it.isNotEmpty() }
    if (palabras.any { it.startsWith("FRESC") }) return Ubicacion.NEVERA
    val esSeco = palabras.any { p ->
        CLAVES_DESPENSA.any { k -> if (k.length <= 4) p == k || p == k + "S" else p.startsWith(k) }
    }
    return if (esSeco) Ubicacion.DESPENSA else Ubicacion.NEVERA
}

/** Nombre normalizado (mayúsculas, sin acentos ni signos) para reconocer el mismo producto entre compras. */
/** Días que dura en la nevera algo ya descongelado. Un "congelado" no es de nevera: se toma un margen corto. */
fun diasTrasDescongelar(categoria: Categoria): Int =
    if (categoria == Categoria.CONGELADOS) 3 else categoria.diasVidaUtil

fun claveUbicacion(nombre: String): String {
    val sb = StringBuilder(nombre.length)
    for (ch in nombre.uppercase()) {
        sb.append(
            when (ch) {
                'Á', 'À', 'Ä', 'Â' -> 'A'
                'É', 'È', 'Ë', 'Ê' -> 'E'
                'Í', 'Ì', 'Ï', 'Î' -> 'I'
                'Ó', 'Ò', 'Ö', 'Ô' -> 'O'
                'Ú', 'Ù', 'Ü', 'Û' -> 'U'
                'Ñ' -> 'N'
                else -> if (ch.isLetterOrDigit()) ch else ' '
            },
        )
    }
    return sb.toString().trim().replace(Regex("""\s+"""), " ")
}
