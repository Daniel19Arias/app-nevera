package com.example.appnevera.domain.ticket

import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.nuevoId
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/**
 * Una línea del ticket convertida en alimento.
 *
 * [reconocido] es false cuando no hemos podido saber qué tipo de producto es: se muestra
 * desmarcado para que el usuario decida si es comida y lo añade.
 */
data class LineaTicket(val alimento: Alimento, val reconocido: Boolean)

data class ResultadoTicket(val lineas: List<LineaTicket>, val total: String?)

/**
 * Interpreta el texto de un ticket de supermercado (formato español) y extrae los alimentos.
 *
 * Es un parser heurístico: se queda con las filas que tienen nombre y precio, descarta
 * cabeceras, pagos, impuestos y productos que no son comida, y estima categoría y caducidad
 * por palabras clave. No es perfecto, por eso el usuario siempre revisa el resultado.
 */
object ParserTicket {

    fun parsear(filas: List<String>, hoy: LocalDate): ResultadoTicket {
        val lineas = mutableListOf<LineaTicket>()
        var total: String? = null

        for (cruda in filas) {
            val fila = cruda.trim().replace(ESPACIOS, " ")
            if (fila.isEmpty()) continue

            val normalizada = fila.sinAcentos().uppercase()
            val palabras = normalizada.split(SEPARADORES).filter { it.isNotEmpty() }

            // Total del ticket
            if ("TOTAL" in palabras && "SUBTOTAL" !in palabras) {
                PRECIO.findAll(fila).lastOrNull()?.let { total = formatearPrecio(it.value) }
                continue
            }

            val precios = PRECIO.findAll(fila).toList()
            if (precios.isEmpty()) continue
            if (PESADO.containsMatchIn(normalizada)) continue
            if (FECHA.containsMatchIn(normalizada)) continue
            if (palabras.any { it in RUIDO }) continue
            if (palabras.any { palabra -> NO_ALIMENTO.any { palabra.startsWith(it) } }) continue

            var texto = PRECIO.replace(fila, " ").replace("€", " ").replace(EUR, " ").trim()

            // Cantidad al principio: "2 YOGUR" o "2x YOGUR"
            var cantidad = 1
            var cantidadEnNombre = false
            CANTIDAD_INICIAL.find(texto)?.let { m ->
                cantidad = m.groupValues[1].toInt().coerceAtLeast(1)
                cantidadEnNombre = true
                texto = texto.removeRange(m.range)
            }
            // Cantidad al final: "PASTA x3 2,79" o "PASTA 3x 2,79"
            if (!cantidadEnNombre) {
                CANTIDAD_FINAL.find(texto)?.let { m ->
                    val n = (m.groups[1] ?: m.groups[2])!!.value.toInt()
                    if (n in 1..99) {
                        cantidad = n
                        cantidadEnNombre = true
                        texto = texto.removeRange(m.range)
                    }
                }
            }
            // Si no la hay, se deduce de "precio unitario + importe": 1,35 → 2,70 son 2 unidades
            if (!cantidadEnNombre && precios.size >= 2) {
                cantidad = unidadesPorPrecio(precios.first().value, precios.last().value) ?: 1
            }

            texto = texto.replace(LETRA_IMPUESTO, "").trim(' ', '*', '-', ':', '.', ',', '€')
            if (texto.count { it.isLetter() } < 3) continue

            val nombreNormalizado = texto.sinAcentos().uppercase()
            val nombrePalabras = texto.sinAcentos().uppercase().split(SEPARADORES).filter { it.isNotEmpty() }
            val clasificacion = clasificar(nombrePalabras)

            val categoria = clasificacion?.categoria ?: Categoria.OTROS
            val dias = clasificacion?.dias ?: categoria.diasVidaUtil

            lineas += LineaTicket(
                alimento = Alimento(
                    id = nuevoId(),
                    nombre = texto.lowercase().replace(ESPACIOS, " ").replaceFirstChar { it.uppercase() },
                    codigoBarras = "",
                    categoria = categoria,
                    fechaCaducidad = hoy.plus(DatePeriod(days = dias)),
                    fechaRegistro = hoy,
                    cantidad = if (cantidad == 1) "1 ud" else "$cantidad uds",
                    sinGluten = SIN_GLUTEN.containsMatchIn(nombreNormalizado),
                ),
                reconocido = clasificacion != null,
            )
        }
        return ResultadoTicket(lineas, total)
    }

    // ---------- Clasificación por palabras clave ----------

    private val SIN_GLUTEN = Regex("""SIN\s*GLUTEN|S/\s*GLUTEN|GLUTEN\s*FREE|(^|\s)S/G(\s|$)""")

    private class Regla(val categoria: Categoria, val dias: Int?, val claves: List<String>)

    /** Se evalúan en orden: la primera que coincide gana. */
    private val REGLAS = listOf(
        Regla(Categoria.CONGELADOS, null, listOf("CONGELAD", "HELADO", "CONGEL")),
        Regla(Categoria.OTROS, 365, listOf("CONSERVA", "LATA", "ATUN", "BONITO", "ANCHOA", "BERBERECHO")),
        Regla(
            Categoria.OTROS, 180,
            listOf(
                "ARROZ", "PASTA", "MACARRON", "ESPAGUETI", "FIDEO", "LENTEJA", "GARBANZO", "ALUBIA",
                "HARINA", "AZUCAR", "CAFE", "GALLETA", "CEREAL", "CACAO", "ACEITE", "VINAGRE", "SAL",
                "MIEL", "MERMELADA", "FRUTOS", "ALMENDRA", "NUEZ", "CHOCOLATE", "TOSTADA",
            ),
        ),
        Regla(Categoria.OTROS, 21, listOf("HUEVO")),
        Regla(Categoria.LACTEOS, 90, listOf("UHT")),
        Regla(Categoria.OTROS, 5, listOf("PAN", "BAGUETTE", "BOLLO", "BOLLERIA", "CROISSANT")),
        Regla(Categoria.SALSAS, null, listOf("SALSA", "KETCHUP", "MAYONESA", "MOSTAZA", "ALIOLI", "FRITO")),
        Regla(
            Categoria.LACTEOS, null,
            listOf("LECHE", "YOGUR", "YOGURT", "QUESO", "MANTEQUILLA", "NATA", "KEFIR", "REQUESON", "CUAJADA", "FLAN", "NATILLA", "BATIDO"),
        ),
        Regla(
            Categoria.CARNE, null,
            listOf(
                "POLLO", "PAVO", "TERNERA", "CERDO", "JAMON", "SALCHICH", "CHORIZO", "LOMO", "BACON",
                "HAMBURGUESA", "FIAMBRE", "PECHUGA", "MUSLO", "CARNE", "CHULETA", "SALCHICHON",
                "MORTADELA", "CORDERO", "PICADA", "ALBONDIGA", "CONTRAMUSLO",
            ),
        ),
        Regla(
            Categoria.PESCADO, null,
            listOf(
                "SALMON", "MERLUZA", "BACALAO", "GAMBA", "LANGOSTINO", "PESCADO", "SARDINA", "DORADA",
                "LUBINA", "PULPO", "MEJILLON", "CALAMAR", "SURIMI", "TRUCHA", "ROBALO",
            ),
        ),
        Regla(
            Categoria.FRUTA, null,
            listOf(
                "MANZANA", "PLATANO", "NARANJA", "FRESA", "PERA", "UVA", "LIMON", "MELON", "SANDIA", "KIWI",
                "MANDARINA", "MELOCOTON", "AGUACATE", "PINA", "CEREZA", "ARANDANO", "FRUTA", "NECTARINA",
                "CIRUELA", "ALBARICOQUE", "PLATANOS", "FRAMBUESA", "MANGO",
            ),
        ),
        Regla(
            Categoria.VERDURA, null,
            listOf(
                "TOMATE", "LECHUGA", "ZANAHORIA", "CEBOLLA", "PIMIENTO", "BROCOLI", "ESPINACA", "CALABACIN",
                "PEPINO", "PATATA", "AJO", "CHAMPINON", "COLIFLOR", "ENSALADA", "BERENJENA", "JUDIA",
                "VERDURA", "ACELGA", "PUERRO", "REMOLACHA", "RABANO", "COL", "REPOLLO", "CHAMPI", "SETA",
            ),
        ),
        Regla(
            Categoria.BEBIDAS, null,
            listOf("AGUA", "ZUMO", "REFRESCO", "COLA", "CERVEZA", "VINO", "TONICA", "ISOTONICA", "BEBIDA", "TE", "INFUSION"),
        ),
    )

    private class Clasificacion(val categoria: Categoria, val dias: Int?)

    private fun clasificar(palabras: List<String>): Clasificacion? {
        for (regla in REGLAS) {
            if (regla.claves.any { clave -> palabras.any { coincide(it, clave) } }) {
                return Clasificacion(regla.categoria, regla.dias)
            }
        }
        return null
    }

    /** Las claves cortas deben coincidir con la palabra entera (SAL no es SALMON); las largas, por prefijo. */
    private fun coincide(palabra: String, clave: String): Boolean =
        if (clave.length <= 4) palabra == clave || palabra == clave + "S" || palabra == clave + "ES"
        else palabra.startsWith(clave)

    // ---------- Descartes ----------

    /** Palabras que delatan filas que no son productos (pago, impuestos, cabecera...). */
    private val RUIDO = setOf(
        "IVA", "CAMBIO", "EFECTIVO", "TARJETA", "VISA", "MASTERCARD", "ENTREGADO", "ENTREGA", "FACTURA",
        "SIMPLIFICADA", "CIF", "NIF", "TEL", "TLF", "WWW", "HTTP", "HTTPS", "GRACIAS", "DESCRIPCION",
        "ARTICULO", "ARTICULOS", "IMPORTE", "PRECIO", "DESCUENTO", "AHORRO", "PUNTOS", "CLIENTE", "FECHA",
        "HORA", "OPERACION", "TICKET", "CAJA", "DEVOLUCION", "REDONDEO", "IMPONIBLE", "CUOTA",
        "AUTORIZACION", "TERMINAL", "COMERCIO", "PAGO", "PAGADO", "CAJERO", "ATENDIDO", "SUBTOTAL", "UNIT",
        "PUNIT", "BANCARIA", "CONTACTLESS", "APROBADA",
    )

    /** Productos que no son comida (se descartan por prefijo). */
    private val NO_ALIMENTO = listOf(
        "BOLSA", "DETERGENTE", "SUAVIZANTE", "LEJIA", "FREGASUELOS", "LAVAVAJILLAS", "PAPEL", "SERVILLETA",
        "PILA", "BOMBILLA", "JABON", "CHAMPU", "DESODORANTE", "COMPRESA", "TAMPON", "PANAL",
        "COLONIA", "DENTIFRICO", "DENTAL", "CEPILLO", "ESPONJA", "BAYETA", "ESTROPAJO", "INSECTICIDA",
        "AMBIENTADOR", "ALUMINIO", "PLASTICO", "LIMPIA", "QUITAMANCHAS", "ALGODON", "TOALLITA",
        "PERRO", "GATO", "MASCOTA", "HIGIENICO", "CUCHILLA", "AFEITAR", "LAVADORA",
    )

    // ---------- Utilidades ----------

    private val ESPACIOS = Regex("""\s+""")
    private val SEPARADORES = Regex("""[ .,:;()/*\-]+""")
    private val PRECIO = Regex("""\d+[.,]\d{2}(?![\dA-Za-z])""")
    private val EUR = Regex("""\bEUR\b""", RegexOption.IGNORE_CASE)
    private val PESADO = Regex("""^\d+[.,]\d+\s*KG""")
    private val FECHA = Regex("""\d{1,2}[/.\-]\d{1,2}[/.\-]\d{2,4}""")
    private val CANTIDAD_INICIAL = Regex("""^(\d{1,2})\s*[xX]?\s+(?=[A-Za-zÀ-ÿ])""")
    private val CANTIDAD_FINAL = Regex("""\s+(?:[xX]\s*(\d{1,2})|(\d{1,2})\s*[xX])(?=[\s*\-:.,]*(?:[A-D])?$)""")
    private val LETRA_IMPUESTO = Regex("""\s+[A-D]$""")

    private fun String.sinAcentos(): String = buildString(length) {
        for (c in this@sinAcentos) {
            append(
                when (c) {
                    'á', 'à', 'ä', 'â' -> 'a'
                    'é', 'è', 'ë', 'ê' -> 'e'
                    'í', 'ì', 'ï', 'î' -> 'i'
                    'ó', 'ò', 'ö', 'ô' -> 'o'
                    'ú', 'ù', 'ü', 'û' -> 'u'
                    'ñ' -> 'n'
                    'ç' -> 'c'
                    'Á', 'À', 'Ä', 'Â' -> 'A'
                    'É', 'È', 'Ë', 'Ê' -> 'E'
                    'Í', 'Ì', 'Ï', 'Î' -> 'I'
                    'Ó', 'Ò', 'Ö', 'Ô' -> 'O'
                    'Ú', 'Ù', 'Ü', 'Û' -> 'U'
                    'Ñ' -> 'N'
                    'Ç' -> 'C'
                    else -> c
                },
            )
        }
    }

    private fun aNumero(precio: String): Double? = precio.replace(',', '.').toDoubleOrNull()

    private fun formatearPrecio(precio: String): String = precio.replace('.', ',') + " €"

    private fun unidadesPorPrecio(unitario: String, importe: String): Int? {
        val u = aNumero(unitario) ?: return null
        val t = aNumero(importe) ?: return null
        if (u <= 0.0) return null
        val ratio = t / u
        val entero = ratio.roundToInt()
        return if (entero in 2..24 && abs(ratio - entero) < 0.02) entero else null
    }
}
