package com.example.appnevera.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class PreferenciasTest {

    @Test
    fun porDefectoTemaDelSistemaYSinNombre() {
        val p = Preferencias(AlmacenPreferenciasEnMemoria())
        assertEquals(ModoTema.SISTEMA, p.modoTema)
        assertEquals("", p.nombreHogar)
    }

    @Test
    fun lasPreferenciasSeGuardanYSeRecuperan() {
        val almacen = AlmacenPreferenciasEnMemoria()
        Preferencias(almacen).apply {
            cambiarTema(ModoTema.OSCURO)
            cambiarNombreHogar("  Los García  ")
        }

        val otra = Preferencias(almacen)
        assertEquals(ModoTema.OSCURO, otra.modoTema)
        assertEquals("Los García", otra.nombreHogar)
    }

    @Test
    fun unTemaDesconocidoVuelveAlSistema() {
        val almacen = AlmacenPreferenciasEnMemoria().apply { guardar("tema", "ROSA") }
        assertEquals(ModoTema.SISTEMA, Preferencias(almacen).modoTema)
    }

    @Test
    fun elNombreSeRecortaA30() {
        val p = Preferencias(AlmacenPreferenciasEnMemoria())
        p.cambiarNombreHogar("a".repeat(50))
        assertEquals(30, p.nombreHogar.length)
    }

    @Test
    fun elSaludoUsaElNombreSiLoHay() {
        assertEquals("Hola", saludo(""))
        assertEquals("Hola", saludo("   "))
        assertEquals("Hola, Los García", saludo(" Los García "))
    }
}
