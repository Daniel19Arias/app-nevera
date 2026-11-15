package com.example.appnevera.domain.ticket

import kotlin.test.Test
import kotlin.test.assertEquals

class AgruparEnFilasTest {

    private fun linea(texto: String, x: Int, y: Int, ancho: Int = 200, alto: Int = 30) =
        LineaOcr(texto, izquierda = x, arriba = y, derecha = x + ancho, abajo = y + alto)

    @Test
    fun juntaNombreYPrecioQueEstanALaMismaAltura() {
        val filas = agruparEnFilas(
            listOf(
                linea("0,89", x = 700, y = 102),
                linea("1 LECHE ENTERA", x = 40, y = 100),
                linea("2,70", x = 700, y = 160),
                linea("2 YOGUR NATURAL", x = 40, y = 158),
            ),
        )

        assertEquals(listOf("1 LECHE ENTERA 0,89", "2 YOGUR NATURAL 2,70"), filas)
    }

    @Test
    fun ordenaLasColumnasDeIzquierdaADerecha() {
        val filas = agruparEnFilas(
            listOf(
                linea("2,70", x = 700, y = 100),
                linea("1,35", x = 500, y = 101),
                linea("YOGUR", x = 100, y = 99),
                linea("2", x = 20, y = 100, ancho = 30),
            ),
        )

        assertEquals(listOf("2 YOGUR 1,35 2,70"), filas)
    }

    @Test
    fun separaLasFilasQueEstanEnAlturasDistintas() {
        val filas = agruparEnFilas(
            listOf(
                linea("PRIMERA", x = 40, y = 100),
                linea("SEGUNDA", x = 40, y = 140),
                linea("TERCERA", x = 40, y = 180),
            ),
        )

        assertEquals(listOf("PRIMERA", "SEGUNDA", "TERCERA"), filas)
    }

    @Test
    fun ignoraLineasVacias() {
        assertEquals(listOf("HOLA"), agruparEnFilas(listOf(linea("  ", 0, 0), linea("HOLA", 0, 100))))
        assertEquals(emptyList(), agruparEnFilas(emptyList()))
    }
}
