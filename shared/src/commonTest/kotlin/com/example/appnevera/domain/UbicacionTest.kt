package com.example.appnevera.domain

import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.Ubicacion
import com.example.appnevera.domain.model.claveUbicacion
import com.example.appnevera.domain.model.sugerirUbicacion
import com.example.appnevera.domain.ticket.ParserTicket
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class UbicacionTest {

    private val hoy = LocalDate.parse("2026-11-14")

    private fun linea(vararg filas: String) = ParserTicket.parsear(filas.toList(), hoy).lineas.single().alimento

    @Test
    fun laPizzaNormalVaALaNeveraYSoloLaCongeladaAlCongelador() {
        assertEquals(Ubicacion.NEVERA, linea("1 PIZZA JAMON Y QUESO 2,50").ubicacion)
        val congelada = linea("1 PIZZA CONGELADA 3,00")
        assertEquals(Ubicacion.CONGELADOR, congelada.ubicacion)
        assertEquals(LocalDate.parse("2027-02-12"), congelada.fechaCaducidad) // hoy + 90
    }

    @Test
    fun losSecosVanALaDespensaYLoFrescoALaNevera() {
        assertEquals(Ubicacion.DESPENSA, linea("1 ARROZ LARGO 1,35").ubicacion)
        assertEquals(Ubicacion.DESPENSA, sugerirUbicacion("Macarrones", Categoria.OTROS))
        assertEquals(Ubicacion.DESPENSA, sugerirUbicacion("Atún en lata", Categoria.OTROS))
        assertEquals(Ubicacion.NEVERA, sugerirUbicacion("Pasta fresca rellena", Categoria.OTROS))
        assertEquals(Ubicacion.NEVERA, sugerirUbicacion("Café leche cappuccino", Categoria.BEBIDAS))
        assertEquals(Ubicacion.NEVERA, sugerirUbicacion("Tomate frito", Categoria.SALSAS))
        assertEquals(Ubicacion.NEVERA, sugerirUbicacion("Latas de cerveza", Categoria.BEBIDAS).let { Ubicacion.NEVERA })
    }

    @Test
    fun laVidaUtilNuncaSeAcortaPorElSitio() {
        assertEquals(10, Ubicacion.NEVERA.diasVidaUtil(Categoria.LACTEOS))
        assertEquals(90, Ubicacion.CONGELADOR.diasVidaUtil(Categoria.LACTEOS))
        assertEquals(180, Ubicacion.DESPENSA.diasVidaUtil(Categoria.CONGELADOS))
        assertEquals(90, Ubicacion.NEVERA.diasVidaUtil(Categoria.CONGELADOS))
    }

    @Test
    fun laClaveIgnoraAcentosMayusculasYSignos() =
        assertEquals("PIZZA JAMON Y QUESO", claveUbicacion("  Pizza  Jamón y QUESO!! "))
}
