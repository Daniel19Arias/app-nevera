package com.example.appnevera.domain

import com.example.appnevera.domain.caducidad.ParserFechaCaducidad
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

class ParserFechaCaducidadTest {

    private val hoy = LocalDate.parse("2026-11-14")
    private fun buscar(vararg f: String) = ParserFechaCaducidad.buscar(f.toList(), hoy)

    @Test
    fun fechaCompletaConBarras() =
        assertEquals(LocalDate.parse("2026-12-20"), buscar("CAD: 20/12/2026"))

    @Test
    fun anioDeDosDigitos() =
        assertEquals(LocalDate.parse("2027-01-05"), buscar("EXP 05.01.27"))

    @Test
    fun mesYAnioVaAlUltimoDiaDelMes() =
        assertEquals(LocalDate.parse("2027-02-28"), buscar("Consumir preferentemente antes de fin: 02/2027"))

    @Test
    fun mesEnTexto() {
        assertEquals(LocalDate.parse("2026-12-15"), buscar("BBE 15 DEC 2026"))
        assertEquals(LocalDate.parse("2026-11-30"), buscar("Cad. NOV 2026"))
        assertEquals(LocalDate.parse("2027-03-01"), buscar("01MAR27"))
    }

    @Test
    fun fechaEnLaLineaSiguienteALaClave() =
        assertEquals(LocalDate.parse("2026-12-01"), buscar("Consumir preferentemente antes de:", "01/12/2026"))

    @Test
    fun prefiereLaFechaConClaveSobreLaDeEnvasado() =
        assertEquals(
            LocalDate.parse("2026-12-20"),
            buscar("ENV 01/11/2026", "CAD 20/12/2026"),
        )

    @Test
    fun sinClaveCogeLaMasTardia() =
        assertEquals(LocalDate.parse("2026-12-20"), buscar("01/11/2026", "20/12/2026"))

    @Test
    fun fechaConEspaciosComoSeparador() {
        assertEquals(LocalDate.parse("2027-02-11"), buscar("11 02 2027"))
        assertEquals(
            LocalDate.parse("2027-02-11"),
            buscar("Mindestens haltbar bis:", "11 02 2027", "L257 Z17---", "44 18:15"),
        )
    }

    @Test
    fun fechaConElSeparadorMalLeidoPorElOcr() {
        assertEquals(LocalDate.parse("2027-02-14"), buscar("14,02,2027"))
        assertEquals(LocalDate.parse("2027-02-14"), buscar("14. 02. 2027"))
    }

    @Test
    fun fechaConElAnioPrimero() =
        assertEquals(LocalDate.parse("2027-02-14"), buscar("BBE 2027-02-14"))

    @Test
    fun laFechaDelLoteNoGanaAlaDeCaducidad() =
        assertEquals(
            LocalDate.parse("2027-02-14"),
            buscar("Consumir preferentemente antes del/Lote:", "14.02.2027", "40 40008437 30626"),
        )

    @Test
    fun noConfundePalabrasQueTerminanEnUnMesConUnaFecha() {
        assertNull(buscar("CONTIENE 12 UDS"))
        assertNull(buscar("ENERGIA 25 G"))
        assertNull(buscar("DECORADO 12"))
    }

    @Test
    fun elNumeroDeLoteNoEsUnaFecha() {
        assertNull(buscar("L:08/31"))
        assertNull(buscar("LOTE 11/27"))
        assertEquals(LocalDate.parse("2026-12-20"), buscar("CAD 20/12/2026 L:08/31"))
    }

    @Test
    fun mesesEscritosEnteros() {
        assertEquals(LocalDate.parse("2027-01-31"), buscar("CAD ENERO 2027"))
        assertEquals(LocalDate.parse("2026-12-31"), buscar("BEST BEFORE DECEMBER 2026"))
    }

    @Test
    fun ignoraPreciosYFechasImposibles() {
        assertNull(buscar("PRECIO 1.25", "0,89 EUR"))
        assertNull(buscar("CAD 31/02/2026"))
    }

    @Test
    fun diaYMesSinAnioDeUnaTapaDeYogur() {
        // Tapa real: "10/12 1835 302 W2": día/mes + hora + lote
        assertEquals(LocalDate.parse("2026-12-10"), buscar("10/12 1835 302 W2"))
        assertEquals(LocalDate.parse("2027-01-05"), ParserFechaCaducidad.buscar(listOf("05/01"), LocalDate.parse("2026-12-20")))
        assertEquals(LocalDate.parse("2026-11-10"), buscar("10/11"))
    }

    @Test
    fun noConfundeMesAnioConDiaMes() {
        assertEquals(LocalDate.parse("2027-02-28"), buscar("EXP 02/27"))
        assertNull(buscar("LOTE 11/27"))
    }
}

class SinGlutenTicketTest {
    @Test
    fun detectaSinGlutenEnElNombre() {
        val r = com.example.appnevera.domain.ticket.ParserTicket.parsear(
            listOf("1 PAN SIN GLUTEN 2,10", "1 LECHE ENTERA 0,89"),
            LocalDate.parse("2026-11-14"),
        )
        assertEquals(listOf(true, false), r.lineas.map { it.alimento.sinGluten })
    }
}
