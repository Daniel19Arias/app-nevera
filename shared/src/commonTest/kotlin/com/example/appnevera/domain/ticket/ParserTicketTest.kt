package com.example.appnevera.domain.ticket

import com.example.appnevera.domain.model.Categoria
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class ParserTicketTest {

    private val hoy = LocalDate.parse("2026-11-13")

    private fun parsear(vararg filas: String) = ParserTicket.parsear(filas.toList(), hoy)

    private val ticketMercadona = arrayOf(
        "MERCADONA, S.A.",
        "C/ MAYOR 12 28001 MADRID",
        "TELEFONO: 912345678",
        "13/11/2026 18:42",
        "FACTURA SIMPLIFICADA: 1234-567-890123",
        "Descripción P. Unit Importe",
        "1 LECHE ENTERA 1L 0,89",
        "2 YOGUR NATURAL 1,35 2,70",
        "1 PECHUGA POLLO 600G 4,50",
        "1 BOLSA PLASTICO 0,15",
        "1 MANZANAS FUJI 2,10",
        "1 DETERGENTE ROPA 6,99",
        "TOTAL (€) 17,33",
        "TARJETA BANCARIA 17,33",
        "IVA 10% 1,58",
        "GRACIAS POR SU VISITA",
    )

    @Test
    fun extraeSoloLosAlimentosDeUnTicketTipo() {
        val resultado = parsear(*ticketMercadona)

        assertEquals(
            listOf("Leche entera 1l", "Yogur natural", "Pechuga pollo 600g", "Manzanas fuji"),
            resultado.lineas.map { it.alimento.nombre },
        )
        assertEquals("17,33 €", resultado.total)
    }

    @Test
    fun descartaBolsasYProductosDeLimpieza() {
        val nombres = parsear(*ticketMercadona).lineas.map { it.alimento.nombre.lowercase() }

        assertFalse(nombres.any { "bolsa" in it })
        assertFalse(nombres.any { "detergente" in it })
    }

    @Test
    fun asignaCategoriaYCaducidadEstimada() {
        val lineas = parsear(*ticketMercadona).lineas.associateBy { it.alimento.nombre }

        val leche = lineas.getValue("Leche entera 1l").alimento
        assertEquals(Categoria.LACTEOS, leche.categoria)
        assertEquals(LocalDate.parse("2026-11-23"), leche.fechaCaducidad) // hoy + 10 días de lácteos
        assertEquals(hoy, leche.fechaRegistro)

        assertEquals(Categoria.CARNE, lineas.getValue("Pechuga pollo 600g").alimento.categoria)
        assertEquals(Categoria.FRUTA, lineas.getValue("Manzanas fuji").alimento.categoria)
        assertTrue(lineas.values.all { it.reconocido })
    }

    @Test
    fun leeLaCantidadDelPrincipioDeLaFila() {
        val yogur = parsear(*ticketMercadona).lineas.first { "Yogur" in it.alimento.nombre }

        assertEquals("2 uds", yogur.alimento.cantidad)
    }

    @Test
    fun deduceLaCantidadDelPrecioUnitarioYElImporte() {
        // Sin cantidad al principio: 1,35 × 2 = 2,70
        val linea = parsear("YOGUR NATURAL 1,35 2,70").lineas.single()

        assertEquals("2 uds", linea.alimento.cantidad)
    }

    @Test
    fun quitaLaLetraDeImpuestoDeLosTicketsDeLidl() {
        val linea = parsear("Leche entera 1,5L 1,25 B").lineas.single()

        assertEquals("Leche entera 1,5l", linea.alimento.nombre)
        assertEquals(Categoria.LACTEOS, linea.alimento.categoria)
        assertEquals("1 ud", linea.alimento.cantidad)
    }

    @Test
    fun ignoraLasFilasDeDetallePorPeso() {
        val resultado = parsear(
            "PLATANOS CANARIAS 2,13",
            "0,534 kg x 3,99 EUR/kg",
        )

        assertEquals(listOf("Platanos canarias"), resultado.lineas.map { it.alimento.nombre })
    }

    @Test
    fun noConfundeSalConSalmonNiSalchichas() {
        val categorias = parsear(
            "1 SALMON AHUMADO 3,50",
            "1 SALCHICHAS FRESCAS 2,10",
            "1 SAL FINA 0,60",
        ).lineas.map { it.alimento.categoria }

        assertEquals(listOf(Categoria.PESCADO, Categoria.CARNE, Categoria.OTROS), categorias)
    }

    @Test
    fun aceiteDeOlivaNoSeTomaPorUnaFilaDeIva() {
        val linea = parsear("1 ACEITE OLIVA VIRGEN 1L 8,95").lineas.single()

        assertEquals("Aceite oliva virgen 1l", linea.alimento.nombre)
        assertTrue(linea.reconocido)
    }

    @Test
    fun productosDeDespensaDuranMucho() {
        val arroz = parsear("1 ARROZ LARGO 1KG 1,20").lineas.single().alimento
        val huevos = parsear("1 HUEVOS CAMPEROS 12 UD 3,10").lineas.single().alimento

        assertEquals(LocalDate.parse("2027-05-12"), arroz.fechaCaducidad) // hoy + 180
        assertEquals(LocalDate.parse("2026-12-04"), huevos.fechaCaducidad) // hoy + 21
    }

    @Test
    fun loQueNoSabeClasificarSeMarcaParaRevisar() {
        val linea = parsear("1 TURRON DE JIJONA 3,50").lineas.single()

        assertFalse(linea.reconocido)
        assertEquals(Categoria.OTROS, linea.alimento.categoria)
    }

    @Test
    fun ignoraCabecerasPagosFechasYTelefonos() {
        val resultado = parsear(
            "MERCADONA, S.A.",
            "13/11/2026 18:42 4,50",
            "EFECTIVO 20,00",
            "CAMBIO 2,67",
            "TEL 912 345 678",
        )

        assertEquals(emptyList(), resultado.lineas)
        assertNull(resultado.total)
    }

    @Test
    fun unTicketVacioNoDaProductos() {
        assertEquals(emptyList(), parsear().lineas)
        assertEquals(emptyList(), parsear("", "   ").lineas)
    }

    @Test
    fun cantidadAlFinalDelNombre() {
        assertEquals("3 uds", parsear("PASTA x3 2,79€").lineas.single().alimento.cantidad)
        assertEquals("2 uds", parsear("YOGUR NATURAL 2X 2,70").lineas.single().alimento.cantidad)
        assertEquals("1 ud", parsear("PASTA 2,79").lineas.single().alimento.cantidad)
    }

    @Test
    fun cantidadConSimboloMultiplicarPegadaOUds() {
        assertEquals("3 uds", parsear("PASTA ×3 2,79").lineas.single().alimento.cantidad)
        assertEquals("3 uds", parsear("PASTAx3 2,79").lineas.single().alimento.cantidad)
        assertEquals("3 uds", parsear("PASTA 3UDS 8,37").lineas.single().alimento.cantidad)
        assertEquals("3 uds", parsear("3 × PASTA 2,79").lineas.single().alimento.cantidad)
        assertEquals("Pasta", parsear("PASTA x3 2,79€").lineas.single().alimento.nombre)
    }

    @Test
    fun pesosYFormatosNoSeConfundenConCantidad() {
        assertEquals("1 ud", parsear("YOGUR 4X125G 1,99").lineas.single().alimento.cantidad)
        assertEquals("1 ud", parsear("PASTA 500G 1,20").lineas.single().alimento.cantidad)
    }

    @Test
    fun ticketRealMercadonaConIvaAlFinal() {
        val r = parsear(
            "MERCADONA, S.A.",
            "17/11/2026 11:25 OP:4476650",
            "Descripción P. Unit Imp.(€)",
            "1 SUAVIZANTE AZUL 1,80",
            "1 PRE LEJIA DENSA LAV 1,25",
            "2 PIZZA JAMON Y QUESO 2,50 5,00",
            "1 + PROTEÍNAS FRESA 1,50",
            "4 CAFÉ LECHE CAPPUCCIN 0,85 3,40",
            "1 3 BOCADILLOS 1,04",
            "2 JAMÓN COCIDO 92% 2,25 4,50",
            "1 PAN M. BLANCO S/GLU 2,74",
            "3 PECHUGA PAVO 92% 2,85 8,55",
            "TOTAL (€) 52,59",
            "ENTREGA EFECTIVO 55,00",
            "DEVOLUCIÓN 2,41",
            "IVA BASE IMPONIBLE (€) CUOTA (€)",
            "4% 12,20 0,49",
            "TOTAL 47,93 4,66",
        )

        assertEquals("52,59 €", r.total)
        assertEquals(52.59, r.totalImporte)
        val porNombre = r.lineas.associateBy { it.alimento.nombre }
        assertEquals("2 uds", porNombre.getValue("Pizza jamon y queso").alimento.cantidad)
        assertEquals(5.00, porNombre.getValue("Pizza jamon y queso").importe)
        assertEquals("4 uds", porNombre.getValue("Café leche cappuccin").alimento.cantidad)
        assertEquals("1 ud", porNombre.getValue("3 bocadillos").alimento.cantidad)
        assertEquals(8.55, porNombre.getValue("Pechuga pavo 92%").importe)
        assertTrue(porNombre.getValue("Pan m. blanco s/glu").alimento.sinGluten)
        assertTrue("Proteínas fresa" in porNombre)
        // Suavizante y lejía no son comida: no aparecen
        assertEquals(7, r.lineas.size)
    }

    @Test
    fun totalSeparadoDelImporteSeRecuperaConLaSumaDeLasLineas() {
        // El OCR separa la letra grande del TOTAL: "TOTAL (€)" y "52,59" en filas distintas
        val r = parsear(
            "1 SUAVIZANTE AZUL 1,80",
            "1 PRE LEJIA DENSA LAV 1,25",
            "2 PIZZA JAMON Y QUESO 2,50 5,00",
            "1 + PROTEÍNAS FRESA 1,50",
            "2 BARRITA RELLENA LECH 2,20 4,40",
            "4 CAFÉ LECHE CAPPUCCIN 0,85 3,40",
            "1 BOTE CHICLE HIERBAB 1,95",
            "1 ÑORAS 1,56",
            "1 3 BOCADILLOS 1,04",
            "2 REC AUTO INFANTIL 1,80 3,60",
            "1 TORTITA MAÍZ SERRANO 1,75",
            "1 PAN M. BLANCO S/GLU 2,74",
            "2 JAMÓN COCIDO 92% 2,25 4,50",
            "2 CHOPPED LATA 1,85 3,70",
            "3 PECHUGA PAVO 92% 2,85 8,55",
            "1 PIMIENTOS SECOS 1,90",
            "1 Q. LONCHAS EDAM TIER 2,00",
            "1 QUESO GOUDA LONCHAS 1,95",
            "TOTAL (€)",
            "52,59",
            "ENTREGA EFECTIVO 55,00",
            "TOTAL 47,93 4,66",
        )

        assertEquals("52,59 €", r.total)
        assertEquals(52.59, r.totalImporte)
    }

    @Test
    fun sinFilaTotalSeUsaLaSumaDeLasLineas() {
        val r = parsear("2 PIZZA JAMON Y QUESO 2,50 5,00", "1 PAN M. BLANCO 2,74")
        assertEquals("7,74 €", r.total)
    }

    @Test
    fun subtotalNoEsElTotalAunqueCuadreConLaSuma() {
        val r = parsear(
            "1 LECHE ENTERA 1,20", "1 YOGUR NATURAL 0,85",
            "SUB-TOTAL 2,05", "DESCUENTO 0,20", "TOTAL 1,85",
        )
        assertEquals("1,85 €", r.total)
        assertEquals(2, r.lineas.size)
    }

    @Test
    fun totalAhorroNoEsElTotal() {
        val r = parsear("1 LECHE ENTERA 1,20", "1 PAN M. BLANCO 1,50", "TOTAL AHORRO 0,30")
        assertEquals("2,70 €", r.total)
    }

    @Test
    fun unDescuentoNoEsUnProducto() {
        val r = parsear(
            "1 LECHE ENTERA 1,20",
            "OFERTA YOGUR NATURAL -0,60",
            "DTO PROMO QUESO 0,40-",
            "1 PAN M. BLANCO 1,50",
        )
        assertEquals(listOf("Leche entera", "Pan m. blanco"), r.lineas.map { it.alimento.nombre })
    }

    @Test
    fun unaLineaConPrecioYDescuentoSeConserva() {
        val r = parsear("1 ARROZ LARGO 1,35 -0,10", "1 PAN M. BLANCO 1,50")
        assertEquals(2, r.lineas.size)
    }

    @Test
    fun importeEscritoAMano() {
        assertEquals(12.5, ParserTicket.importeDeTexto("12,50"))
        assertEquals(12.5, ParserTicket.importeDeTexto("12.5"))
        assertEquals(3.0, ParserTicket.importeDeTexto("3"))
        assertEquals(1234.56, ParserTicket.importeDeTexto("1.234,56"))
        assertEquals(null, ParserTicket.importeDeTexto("12,5.3"))
        assertEquals(null, ParserTicket.importeDeTexto("abc"))
    }

    @Test
    fun textoRealDelOcrConRuido() {
        val r = parsear(
            "MERCADONA,", "S.A.", "A-46103834",
            "FACTURA SIMPLIFICADA: 3056-011-186245 7/11/2026 11:25 OP:447665U",
            "Descripción P. Unit Imp.(€)",
            "1 SUAVIZANTE AZUL 1,80",
            "1 PRE LEJTA DENSA LAV 1,25",
            "2 PIZZA JAMON Y QUESO 2,50 5,00",
            "1+ PROTEÍNAS FRESA 1,50",
            "2 BARRITA RELLENA LECH 2,20 4,40",
            "4 CAFÉ LECHE CAPPUCCIN 0,85 3,40",
            "1 BOTE CHICLE HIERBAB 1,95",
            "1 NORAS 1,56",
            "13 BOCADILLOS 1,04",
            "2 REC AUTO INFANTIL1,80 3,60",
            "1 TORTITA MAÍZ SERRANO 1,76",
            "1 PAN M. BLANCO S/GLU 2,74",
            "2 JAMON COCIDO 92% 2,25 4,50",
            "2 CHOPPED LATA 1,85 3,70",
            "3 PECHUGA PAVO 92% 2,858,55",
            "1 PIMIENTOs SECOSAUDA,90",
            "1 0. LONCHAS EDAM TIERonoo 2,00",
            "1 QUESO GOUDA LONCHASu o95",
            "audcer oponlUIAL €)o52.59",
            "ENIREGA EFECTIYVO 5,00",
            "DEVOLLCION 241",
            "IVA BASE TMPONIBLE (€) CUOTA (€)",
            "12,20 0,49",
            "no 47,93coth a 4,66",
            "TOTAL",
        )

        assertEquals(52.59, r.totalImporte)
        assertEquals("52,59 €", r.total)
        val n = r.lineas.associateBy { it.alimento.nombre }
        assertEquals("1 ud", n.getValue("3 bocadillos").alimento.cantidad)
        assertEquals("3 uds", n.getValue("Pechuga pavo 92%").alimento.cantidad)
        assertEquals(8.55, n.getValue("Pechuga pavo 92%").importe)
        assertTrue("Proteínas fresa" in n)
        // Filas de pago y total deformado no son productos
        assertTrue(r.lineas.none { "efecti" in it.alimento.nombre.lowercase() || "audcer" in it.alimento.nombre.lowercase() })
    }

    @Test
    fun ticketAlcampoRepetidosMultiplicadorYTotalTot() {
        val r = parsear(
            "SIMPLIFICADA",
            "PASTA PLUMAS SIN 2,42 B",
            "PASTA PLUMAS SIN 2,42 B",
            "GALLETA CHOCO 1,49 B",
            "DANET VAINILLA 3,59 B",
            "PASTA FETTUCCINE 2,03 B",
            "CEREALES CORN FL 2,95 B",
            "3x2,95 B",
            "CEREALES CORN FL 8,85",
            "TOT 23,75",
            "23,75",
            "€ EFECIIVO 00",
            "CAMBIO",
            "9",
            "NUM TOTAL ART. VENDID0S",
            "Inp. Base Cuota",
            "2,16",
            "B IVA 10,0021,59",
        )
        assertEquals("23,75 €", r.total)
        val n = r.lineas.associateBy { it.alimento.nombre }
        assertEquals(5, r.lineas.size)
        assertEquals("2 uds", n.getValue("Pasta plumas sin").alimento.cantidad)
        assertEquals("3 uds", n.getValue("Cereales corn fl").alimento.cantidad)
        assertEquals("1 ud", n.getValue("Galleta choco").alimento.cantidad)
    }

    @Test
    fun cabeceraConMultiplicadorYNombreEnLaMismaFila() {
        val r = parsear(
            "PASTA FETTUCCINE 2,03 B",
            "3X 2,95 CEREALES CORN FL 2,95 B",
            "B",
            "CEREALES CORN FL 8,85",
            "TOT 23,75",
        )
        val n = r.lineas.associateBy { it.alimento.nombre }
        assertEquals(2, r.lineas.size)
        assertEquals("3 uds", n.getValue("Cereales corn fl").alimento.cantidad)
        assertEquals(8.85, n.getValue("Cereales corn fl").importe)
    }
}
