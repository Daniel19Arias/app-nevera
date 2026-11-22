package com.example.appnevera.domain

import com.example.appnevera.domain.model.coincideBusqueda
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BusquedaTest {

    @Test
    fun ignoraMayusculasYTildes() {
        assertTrue(coincideBusqueda("Jamón cocido 150 g", "jamon"))
        assertTrue(coincideBusqueda("LECHE ENTERA", "leche"))
    }

    @Test
    fun cadaPalabraDebeAparecerEnCualquierOrden() {
        assertTrue(coincideBusqueda("Leche entera 1 L", "ent lec"))
        assertFalse(coincideBusqueda("Leche entera 1 L", "leche soja"))
    }

    @Test
    fun consultaVaciaOSoloEspaciosCoincideConTodo() {
        assertTrue(coincideBusqueda("Queso", ""))
        assertTrue(coincideBusqueda("Queso", "   "))
    }

    @Test
    fun noEncuentraLoQueNoEsta() = assertFalse(coincideBusqueda("Yogur natural", "salmon"))
}
