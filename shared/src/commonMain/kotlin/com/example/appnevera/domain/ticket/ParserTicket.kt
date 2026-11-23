package com.example.appnevera.domain.ticket

import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.nuevoId
import com.example.appnevera.domain.model.sugerirUbicacion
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
data class LineaTicket(
    val alimento: Alimento,
    val reconocido: Boolean,
    /** Importe de la línea (precio × cantidad), si se pudo leer. */
    val importe: Double? = null,
)

data class ResultadoTicket(
    val lineas: List<LineaTicket>,
    val total: String?,
    /** Total del ticket como número (incluye lo que no es comida), para el gasto. */
    val totalImporte: Double? = null,
)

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
        // Importes de las filas "TOTAL": el primero es el del ticket (el último es el de la tabla de IVA)
        val candidatos = mutableListOf<Double>()
        // Tras la cabecera de la tabla de IVA ya no hay productos (solo base, cuota y totales)
        var enTablaIva = false
        // Fila suelta "3x2,95 B": el multiplicador es de la línea de producto que viene después
        var multiplicador: Int? = null

        for ((indice, cruda) in filas.withIndex()) {
            val fila = cruda.trim().replace(ESPACIOS, " ").replace(PRECIOS_PEGADOS, "$1 ")
            if (fila.isEmpty()) continue

            val normalizada = fila.sinAcentos().uppercase()
            val palabras = normalizada.split(SEPARADORES).filter { it.isNotEmpty() }

            // "SUB-TOTAL 25,30" (el OCR o la tienda lo separan) no es el total del ticket ni un producto
            if (SUBTOTAL.containsMatchIn(normalizada)) continue

            // Total del ticket
            val tieneTotal = ("TOTAL" in palabras || "TOT" in palabras) && "SUBTOTAL" !in palabras
            // "TOTAL AHORRO 1,20" / "TOTAL DESCUENTOS": es lo que se ahorró, no lo que se pagó
            if (tieneTotal && palabras.any { it in PALABRAS_AHORRO }) continue
            val totalDeformado = ("(€" in fila || "€)" in fila) && PRECIO.containsMatchIn(fila) && !fila.first().isDigit()
            if (tieneTotal || totalDeformado) {
                // La letra grande del TOTAL hace que el OCR a veces separe la palabra del importe:
                // entonces el importe está solo en la fila siguiente (o la anterior).
                val propio = PRECIO.findAll(fila).lastOrNull()?.value
                val vecino = listOf(filas.getOrNull(indice + 1), filas.getOrNull(indice - 1))
                    .firstNotNullOfOrNull { f ->
                        f?.trim()?.takeIf { t -> t.none { it.isLetter() } }?.let { PRECIO.findAll(it).lastOrNull()?.value }
                    }
                (propio ?: vecino)?.let { v -> aNumero(v)?.let { candidatos += it } }
                continue
            }

            if ("IVA" in palabras || "CUOTA" in palabras || "IMPONIBLE" in palabras) enTablaIva = true
            if (enTablaIva) continue

            val mult = MULTIPLICADOR.matchEntire(fila)
            if (mult != null) {
                multiplicador = mult.groupValues[1].toInt()
                // La línea anterior con ese mismo precio es la cabecera "NOMBRE precio unitario" del bloque
                // "NOMBRE / 3x2,95 / NOMBRE 8,85": no es otra unidad, se descarta.
                val unitario = aNumero(mult.groupValues[2])
                if (unitario != null && lineas.lastOrNull()?.importe == unitario) lineas.removeAt(lineas.lastIndex)
                continue
            }

            val precios = PRECIO.findAll(fila).toList()
            if (precios.isEmpty()) continue
            // "OFERTA YOGUR -0,60" / "DTO 0,60-": un descuento no es un producto
            if (NEGATIVO.findAll(fila).count() >= precios.size) continue
            if (PESADO.containsMatchIn(normalizada)) continue
            if (FECHA.containsMatchIn(normalizada)) continue
            if (palabras.any { p -> p in RUIDO || RUIDO.any { r -> casiIgual(p, r) } }) continue
            if (palabras.any { palabra -> NO_ALIMENTO.any { palabra.startsWith(it) } }) continue

            var texto = PRECIO.replace(fila, " ").replace("€", " ").replace(EUR, " ").trim()
                .replace(BASURA_INICIAL, "")        // "Intro 1 ÑORAS" → "1 ÑORAS"
                .replace(CANTIDAD_CON_PUNTO, "$1 Q. ") // "10. LONCHAS" es "1 Q. LONCHAS"

            // Cantidad al principio: "2 YOGUR" o "2x YOGUR"
            var cantidad = 1
            var cantidadEnNombre = false
            CANTIDAD_INICIAL.find(texto)?.let { m ->
                val digitos = m.groupValues[1]
                if (digitos.length == 2 && precios.size == 1) {
                    // Con un solo precio la cantidad es 1: el OCR pegó "1 3 BOCADILLOS" como "13 BOCADILLOS"
                    cantidad = digitos.take(1).toInt().coerceAtLeast(1)
                    texto = digitos.drop(1) + " " + texto.removeRange(m.range)
                } else {
                    cantidad = digitos.toInt().coerceAtLeast(1)
                    texto = texto.removeRange(m.range)
                }
                cantidadEnNombre = true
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

            if (multiplicador != null && !cantidadEnNombre && precios.size == 1) {
                cantidad = multiplicador.coerceAtLeast(1)
            }
            multiplicador = null

            texto = texto.replace(LETRA_IMPUESTO, "").trim(' ', '*', '-', ':', '.', ',', '€', '+')
                .replace(ABREV_QUESO, "QUESO ") // "Q. LONCHAS" → "QUESO LONCHAS"
            if (texto.count { it.isLetter() } < 3) continue

            val nombreNormalizado = texto.sinAcentos().uppercase()
            val nombrePalabras = texto.sinAcentos().uppercase().split(SEPARADORES).filter { it.isNotEmpty() }
            val clasificacion = clasificar(nombrePalabras)

            val categoria = clasificacion?.categoria ?: Categoria.OTROS
            val dias = clasificacion?.dias ?: categoria.diasVidaUtil

            val ubicacion = sugerirUbicacion(nombreNormalizado, categoria)

            lineas += LineaTicket(
                alimento = Alimento(
                    id = nuevoId(),
                    nombre = texto.lowercase().replace(ESPACIOS, " ").replaceFirstChar { it.uppercase() },
                    codigoBarras = "",
                    categoria = categoria,
                    fechaCaducidad = hoy.plus(DatePeriod(days = maxOf(dias, ubicacion.diasMinimos))),
                    fechaRegistro = hoy,
                    cantidad = if (cantidad == 1) "1 ud" else "$cantidad uds",
                    sinGluten = SIN_GLUTEN.containsMatchIn(nombreNormalizado),
                    ubicacion = ubicacion,
                ),
                reconocido = clasificacion != null,
                importe = aNumero(precios.last().value),
            )
        }
        // El total del ticket es el que cuadra con la suma de las líneas; si ninguno cuadra, el mayor
        // (los demás "TOTAL" son de la tabla de IVA y siempre son menores).
        // Sin ninguna fila "TOTAL" legible, se usa la suma de las líneas (si todas tienen importe).
        val importes = lineas.map { it.importe }
        val suma = if (importes.isNotEmpty() && importes.all { it != null }) importes.sumOf { it!! } else null
        val elegido = candidatos.firstOrNull { suma != null && abs(it - suma) < 0.005 }
            ?: candidatos.maxOrNull()
            ?: suma
        return ResultadoTicket(unirRepetidas(lineas), elegido?.let(::formatearImporte), elegido)
    }

    /** Un mismo producto escaneado varias veces sale en líneas distintas: se junta sumando unidades e importe. */
    private fun unirRepetidas(lineas: List<LineaTicket>): List<LineaTicket> {
        val unidas = LinkedHashMap<String, LineaTicket>()
        for (l in lineas) {
            val clave = l.alimento.nombre.sinAcentos().lowercase()
            val previa = unidas[clave]
            if (previa == null) {
                unidas[clave] = l
                continue
            }
            val nPrevia = unidadesDe(previa.alimento.cantidad)
            // "3X 2,95 CEREALES 2,95" seguido de "CEREALES 8,85": la segunda es el importe total (3 × 2,95)
            // de la misma compra, no otras unidades
            val pi = previa.importe
            val li = l.importe
            if (nPrevia > 1 && pi != null && li != null && abs(li - pi * nPrevia) < 0.015) {
                unidas[clave] = previa.copy(importe = li)
                continue
            }
            val n = nPrevia + unidadesDe(l.alimento.cantidad)
            val importe = listOfNotNull(previa.importe, l.importe).takeIf { it.isNotEmpty() }?.sum()
            unidas[clave] = previa.copy(
                alimento = previa.alimento.copy(cantidad = if (n == 1) "1 ud" else "$n uds"),
                importe = importe,
            )
        }
        return unidas.values.toList()
    }

    private fun unidadesDe(cantidad: String): Int = cantidad.substringBefore(' ').toIntOrNull() ?: 1

    // ---------- Clasificación por palabras clave ----------

    private val SIN_GLUTEN = Regex("""SIN\s*GLUTEN|S/\s*GLU(TEN)?|GLUTEN\s*FREE|(^|\s)S/G(\s|$)""")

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

    /** Categoría que se deduce del nombre de un producto, o null si no se reconoce ("papel de cocina"). */
    fun categoriaDe(nombre: String): Categoria? =
        clasificar(nombre.sinAcentos().uppercase().split(SEPARADORES).filter { it.isNotEmpty() })?.categoria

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
    private val NEGATIVO = Regex("""(?:^|[\s(])-\s?\d+[.,]\d{2}(?![\dA-Za-z])|\d+[.,]\d{2}-(?!\w)""")
    private val SUBTOTAL = Regex("""SUB[\s\-.]*TOTAL""")
    private val PALABRAS_AHORRO = setOf("AHORRO", "AHORROS", "DESCUENTO", "DESCUENTOS", "DTO", "DTOS")
    private val IMPORTE_SIMPLE = Regex("""\d+([.,]\d{1,2})?""")
    private val IMPORTE_MILES = Regex("""\d{1,3}(\.\d{3})+(,\d{1,2})?""")
    // "2,858,55" (dos precios sin espacio): se separan
    private val PRECIOS_PEGADOS = Regex("""(\d[.,]\d{2})(?=\d+[.,]\d{2})""")
    private val SEPARADORES = Regex("""[ .,:;()/*\-]+""")
    private val PRECIO = Regex("""\d+[.,]\d{2}(?![\dA-Za-z])""")
    private val EUR = Regex("""\bEUR\b""", RegexOption.IGNORE_CASE)
    private val PESADO = Regex("""^\d+[.,]\d+\s*KG""")
    private val FECHA = Regex("""\d{1,2}[/.\-]\d{1,2}[/.\-]\d{2,4}""")
    // "×" (multiplicar) es lo que suele devolver el OCR en lugar de la x.
    private val MULTIPLICADOR = Regex("""^(\d{1,2})\s*[xX×]\s*(\d+[.,]\d{2})(?:\s*[A-D])?$""")
    private val BASURA_INICIAL = Regex("""^(?:intro|supr|enter|tab|ctrl|alt|esc)\s+(?=\d{1,2}\s+\S)""", RegexOption.IGNORE_CASE)
    private val CANTIDAD_CON_PUNTO = Regex("""^(\d)0[.,]\s+""")
    private val ABREV_QUESO = Regex("""^[Qq0O][.,]\s*""")
    private val CANTIDAD_INICIAL = Regex("""^(\d{1,2})\s*[xX×+]?\s+(?=\S)""")
    // Al final del nombre: "PASTA x3", "PASTA ×3", "PASTAx3", "PASTA 3x", "PASTA 3 UDS"
    private val CANTIDAD_FINAL = Regex(
        """(?:\s+|(?<=[A-Za-zÀ-ÿ]))(?:[xX×]\s*(\d{1,2})|(\d{1,2})\s*(?:[xX×]|UDS?\b))(?=[\s*\-:.,]*(?:[A-D])?$)""",
        RegexOption.IGNORE_CASE,
    )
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

    /** Palabras largas que difieren en un solo carácter (el OCR lee "ENIREGA" por "ENTREGA"). */
    private fun casiIgual(a: String, b: String): Boolean {
        if (b.length < 7 || a.length < 6 || abs(a.length - b.length) > 1) return false
        var i = 0
        var j = 0
        var dif = 0
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) {
                i++; j++
            } else {
                if (++dif > 1) return false
                when {
                    a.length > b.length -> i++
                    a.length < b.length -> j++
                    else -> { i++; j++ }
                }
            }
        }
        return dif + (a.length - i) + (b.length - j) <= 1
    }

    /**
     * Importe escrito a mano: "12,50", "12.5", "1.234,56" (punto de miles). Cualquier otra cosa
     * ("12,5.3", "abc") da null en vez de adivinar.
     */
    fun importeDeTexto(texto: String): Double? {
        val t = texto.trim().removeSuffix("€").trim().replace(" ", "")
        return when {
            IMPORTE_SIMPLE.matches(t) -> t.replace(',', '.').toDoubleOrNull()
            IMPORTE_MILES.matches(t) -> t.replace(".", "").replace(',', '.').toDoubleOrNull()
            else -> null
        }
    }

    private fun aNumero(precio: String): Double? = precio.replace(',', '.').toDoubleOrNull()

    private fun formatearImporte(valor: Double): String {
        val centimos = kotlin.math.round(valor * 100).toLong()
        return "${centimos / 100},${(centimos % 100).toString().padStart(2, '0')} €"
    }

    private fun unidadesPorPrecio(unitario: String, importe: String): Int? {
        val u = aNumero(unitario) ?: return null
        val t = aNumero(importe) ?: return null
        if (u <= 0.0) return null
        val ratio = t / u
        val entero = ratio.roundToInt()
        return if (entero in 2..24 && abs(ratio - entero) < 0.02) entero else null
    }
}
