package com.example.appnevera.domain.caducidad

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * Busca en el texto leído de un envase la fecha de caducidad / consumo preferente.
 * Soporta dd/mm (sin año, el más próximo), dd/mm/aaaa, dd.mm.aa, mm/aaaa (último día del mes) y "15 NOV 2026" / "NOV 2026".
 * Si hay varias fechas (p. ej. envasado y caducidad) prefiere las que van junto a CAD/EXP/BBE…
 * y, entre las candidatas, la más tardía.
 */
object ParserFechaCaducidad {

    private val CLAVES = Regex(
        """CAD|EXP|BBE|BEST|BEFORE|USE BY|CONSUM|PREFERENTE|VALIDO|VALIDADE|VENC|MINDESTENS|HALTBAR|VERBRAUCH|DLC|DDM""",
    )

    // El OCR confunde el separador y muchos envases lo imprimen con espacios: "11 02 2027", "14,02,2027".
    // Con año de 4 dígitos (20xx) se admite cualquier separador; con año de 2 dígitos solo / . -
    private val COMPLETA_LIBRE = Regex("""\b(\d{1,2})\s?[/.,\-\s]\s?(\d{1,2})\s?[/.,\-\s]\s?(20\d{2})\b""")
    private val ISO = Regex("""\b(20\d{2})[/.\-](\d{1,2})[/.\-](\d{1,2})\b""")

    private val COMPLETA = Regex("""\b(\d{1,2})[/.\-](\d{1,2})[/.\-](\d{4}|\d{2})\b""")
    private val MES_ANIO = Regex("""\b(\d{1,2})[/\-](\d{4}|\d{2})\b""")
    private val MES_TEXTO = Regex(
        """(?:\b(\d{1,2})\s*[-/. ]?\s*)?((?:ENE|JAN|FEB|MAR|ABR|APR|MAY|JUN|JUL|AGO|AUG|SEP|SET|OCT|NOV|DIC|DEC)[A-Z]*)\.?\s*[-/. ]?\s*(\d{4}|\d{2})\b""",
    )
    // Solo palabras que son de verdad un mes: evita "CONTIENE 12", "ENERGIA 25 G"…
    private val PALABRAS_MES = setOf(
        "ENE", "ENERO", "JAN", "JANUARY", "FEB", "FEBRERO", "FEBRUARY", "MAR", "MARZO", "MARCH",
        "ABR", "ABRIL", "APR", "APRIL", "MAY", "MAYO", "JUN", "JUNIO", "JUNE", "JUL", "JULIO", "JULY",
        "AGO", "AGOSTO", "AUG", "AUGUST", "SEP", "SEPT", "SEPTIEMBRE", "SETIEMBRE", "SET",
        "OCT", "OCTUBRE", "OCTOBER", "NOV", "NOVIEMBRE", "NOVEMBER", "DIC", "DICIEMBRE", "DEC", "DECEMBER",
    )
    // "L:08/31", "LOTE 11/27": el número de lote no es una fecha
    private val LOTE_ANTES = Regex("""(?:^|[^A-Z])(?:L|LOT|LOTE)$""")
    private val MESES = listOf(
        "ENE" to 1, "JAN" to 1, "FEB" to 2, "MAR" to 3, "ABR" to 4, "APR" to 4, "MAY" to 5,
        "JUN" to 6, "JUL" to 7, "AGO" to 8, "AUG" to 8, "SEP" to 9, "SET" to 9, "OCT" to 10,
        "NOV" to 11, "DIC" to 12, "DEC" to 12,
    ).toMap()

    fun buscar(filas: List<String>, hoy: LocalDate): LocalDate? {
        val conClave = mutableListOf<LocalDate>()
        val resto = mutableListOf<LocalDate>()
        filas.forEachIndexed { i, fila ->
            val texto = fila.uppercase()
            val anterior = filas.getOrNull(i - 1)?.uppercase().orEmpty()
            val esClave = CLAVES.containsMatchIn(texto) || CLAVES.containsMatchIn(anterior)
            val destino = if (esClave) conClave else resto
            destino += fechasDe(texto, hoy)
        }
        val validas = { l: List<LocalDate> -> l.filter { it.year in (hoy.year - 1)..(hoy.year + 10) } }
        return validas(conClave).maxOrNull() ?: validas(resto).maxOrNull()
    }

    private fun fechasDe(linea: String, hoy: LocalDate): List<LocalDate> {
        val fechas = mutableListOf<LocalDate>()
        var texto = linea

        for (m in ISO.findAll(texto)) {
            val (a, mes, d) = m.destructured
            fecha(a.toInt(), mes.toInt(), d.toInt())?.let { fechas += it }
        }
        texto = ISO.replace(texto, " ")

        for (m in COMPLETA_LIBRE.findAll(texto)) {
            val (d, mes, a) = m.destructured
            fecha(a.toInt(), mes.toInt(), d.toInt())?.let { fechas += it }
        }
        texto = COMPLETA_LIBRE.replace(texto, " ")

        for (m in COMPLETA.findAll(texto)) {
            val (d, mes, a) = m.destructured
            fecha(anio(a), mes.toInt(), d.toInt())?.let { fechas += it }
        }
        texto = COMPLETA.replace(texto, " ")

        for (m in MES_TEXTO.findAll(texto)) {
            val (d, palabra, a) = m.destructured
            val inicio = m.groups[2]!!.range.first
            if (inicio > 0 && texto[inicio - 1].isLetter()) continue // el mes es el final de otra palabra
            if (palabra !in PALABRAS_MES) continue
            val mes = MESES[palabra.take(3)] ?: continue
            val f = if (d.isEmpty()) finDeMes(anio(a), mes) else fecha(anio(a), mes, d.toInt())
            f?.let { fechas += it }
        }
        texto = MES_TEXTO.replace(texto, " ")

        for (m in MES_ANIO.findAll(texto)) {
            val antes = texto.substring(0, m.range.first).trimEnd(' ', ':', '.', '-', '#')
            if (LOTE_ANTES.containsMatchIn(antes)) continue
            val (x, y) = m.destructured
            // "10/12" en una tapa de yogur es día/mes sin año; como mes/año sería 2012, imposible hoy.
            if (y.length == 2 && y.toInt() in 1..12 && x.toInt() in 1..31 && anio(y) < hoy.year - 1) {
                diaYMesSinAnio(x.toInt(), y.toInt(), hoy)?.let { fechas += it }
                continue
            }
            finDeMes(anio(y), x.toInt())?.let { fechas += it }
        }
        return fechas
    }

    /** El año no viene impreso: la próxima vez que cae ese día (admite hasta 60 días ya pasado). */
    private fun diaYMesSinAnio(dia: Int, mes: Int, hoy: LocalDate): LocalDate? {
        val esteAnio = fecha(hoy.year, mes, dia) ?: return null
        return if (esteAnio >= hoy.minus(DatePeriod(days = 60))) esteAnio else fecha(hoy.year + 1, mes, dia)
    }

    private fun anio(texto: String): Int = texto.toInt().let { if (it < 100) 2000 + it else it }

    private fun fecha(anio: Int, mes: Int, dia: Int): LocalDate? =
        try {
            LocalDate(anio, mes, dia)
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun finDeMes(anio: Int, mes: Int): LocalDate? =
        fecha(anio, mes, 1)?.plus(DatePeriod(months = 1))?.minus(DatePeriod(days = 1))
}
