package com.example.appnevera.domain

import com.example.appnevera.domain.ticket.EdicionLinea
import com.example.appnevera.domain.ticket.ParserTicket
import com.example.appnevera.domain.ticket.comoEdicion
import com.example.appnevera.domain.ticket.editada
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

class EdicionLineaTest {

    private val linea = ParserTicket.parsear(listOf("2 LECHE ENTERA 2,40"), LocalDate.parse("2026-11-21")).lineas.single()

    @Test
    fun corrigeNombreUnidadesEImporte() {
        val l = linea.editada(EdicionLinea("Leche semi", 3, 3.6))
        assertEquals("Leche semi", l.alimento.nombre)
        assertEquals("3 uds", l.alimento.cantidad)
        assertEquals(3.6, l.importe)
    }

    @Test
    fun sinCambiosDejaLaLineaIgual() {
        assertEquals(linea, linea.editada(linea.comoEdicion()))
    }

    @Test
    fun nombreVacioSeIgnoraEImporteNoPositivoSeDescarta() {
        val l = linea.editada(EdicionLinea("  ", 2, 0.0))
        assertEquals(linea.alimento.nombre, l.alimento.nombre)
        assertNull(l.importe)
    }
}
