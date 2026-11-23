package com.example.appnevera.domain.gastos

import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.LineaCompra
import com.example.appnevera.domain.model.Retirada
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

class DesperdicioEurosTest {

    private fun linea(fecha: String, nombre: String, uds: Int, importe: Double) =
        LineaCompra(LocalDate.parse(fecha), nombre, uds, importe)

    private var n = 0
    private fun retirada(nombre: String, cat: Categoria, uds: Int, consumida: Boolean = false, fecha: String = "2026-11-10") =
        Retirada("r${n++}", LocalDate.parse(fecha), nombre, cat, uds, consumida)

    @Test
    fun usaElPrecioPorUnidadDeLaCompraMasRecienteDelMismoProducto() {
        val lineas = listOf(
            linea("2026-10-01", "Leche entera", 1, 1.00),
            linea("2026-11-05", "LECHE", 2, 2.60), // 1,30 € la unidad: la más reciente
        )
        val r = listOf(retirada("Leche semidesnatada 1 L", Categoria.LACTEOS, 2)).importeTiradoDe(2026, 11, lineas)!!
        assertEquals(2.60, r.importe, 1e-9)
        assertEquals(0, r.sinPrecio)
    }

    @Test
    fun siNoHayDeEseProductoUsaLaMediaDeLaCategoria() {
        val lineas = listOf(linea("2026-11-01", "Manzanas", 1, 2.0), linea("2026-11-02", "Pera", 1, 4.0))
        val r = listOf(retirada("Fresas", Categoria.FRUTA, 2)).importeTiradoDe(2026, 11, lineas)!!
        assertEquals(6.0, r.importe, 1e-9) // media 3,00 × 2 unidades
    }

    @Test
    fun sinNingunPrecioCuentaComoSinPrecioYNoSuma() {
        val r = listOf(retirada("Salmón", Categoria.PESCADO, 1)).importeTiradoDe(2026, 11, emptyList())!!
        assertEquals(0.0, r.importe)
        assertEquals(1, r.sinPrecio)
        assertEquals(1, r.totalTiradas)
    }

    @Test
    fun soloCuentaLoTiradoDelMesNuncaLoConsumido() {
        val lineas = listOf(linea("2026-11-01", "Pollo", 1, 5.0))
        val retiradas = listOf(
            retirada("Pollo", Categoria.CARNE, 1, consumida = true),
            retirada("Pollo", Categoria.CARNE, 1, fecha = "2026-10-20"),
            retirada("Pollo", Categoria.CARNE, 1),
        )
        assertEquals(5.0, retiradas.importeTiradoDe(2026, 11, lineas)!!.importe, 1e-9)
    }

    @Test
    fun mesSinNadaTiradoDaNull() {
        assertNull(listOf(retirada("Pollo", Categoria.CARNE, 1, consumida = true)).importeTiradoDe(2026, 11, emptyList()))
    }
}
