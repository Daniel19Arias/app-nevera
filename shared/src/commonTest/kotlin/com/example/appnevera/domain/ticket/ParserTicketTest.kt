package com.example.appnevera.domain.ticket

import com.example.appnevera.domain.model.Categoria
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
}
