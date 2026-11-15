package com.example.appnevera

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.ticket.ParserTicket
import com.example.appnevera.ticket.reconocerFilasTicket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Prueba de extremo a extremo del lector de tickets: dibuja un ticket en un bitmap,
 * lo lee con el OCR real de ML Kit y lo interpreta con el parser.
 *
 * Ojo: el ticket dibujado es limpio y nítido; una foto real con sombras o arrugas es más difícil.
 */
@RunWith(AndroidJUnit4::class)
class TicketOcrInstrumentedTest {

    /** Cada elemento: texto de la izquierda y texto de la derecha (precios), en la misma fila. */
    private val filasDelTicket = listOf(
        "MERCADONA, S.A." to "",
        "C/ MAYOR 12 MADRID" to "",
        "13/11/2026 18:42" to "",
        "1 LECHE ENTERA 1L" to "0,89",
        "2 YOGUR NATURAL" to "1,35  2,70",
        "1 PECHUGA POLLO 600G" to "4,50",
        "1 BOLSA PLASTICO" to "0,15",
        "1 MANZANAS FUJI" to "2,10",
        "1 DETERGENTE ROPA" to "6,99",
        "TOTAL (EUR)" to "17,33",
    )

    private fun dibujarTicket(): Bitmap {
        val bitmap = Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888)
        val lienzo = Canvas(bitmap)
        lienzo.drawColor(Color.WHITE)
        val pincel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 42f
            typeface = Typeface.MONOSPACE
        }
        filasDelTicket.forEachIndexed { i, (izquierda, derecha) ->
            val y = 90f + i * 85f
            lienzo.drawText(izquierda, 40f, y, pincel)
            if (derecha.isNotEmpty()) lienzo.drawText(derecha, 640f, y, pincel)
        }
        return bitmap
    }

    @Test
    fun leeUnTicketYExtraeLosAlimentos() {
        var filas: List<String>? = null
        val terminado = CountDownLatch(1)

        reconocerFilasTicket(dibujarTicket()) {
            filas = it
            terminado.countDown()
        }
        assertTrue("El OCR no respondió a tiempo", terminado.await(60, TimeUnit.SECONDS))

        val leidas = filas
        assertNotNull("El OCR falló", leidas)
        Log.i("TicketOcrTest", "FILAS LEIDAS:\n" + leidas!!.joinToString("\n"))

        val resultado = ParserTicket.parsear(leidas, LocalDate.parse("2026-11-13"))
        Log.i(
            "TicketOcrTest",
            "PRODUCTOS:\n" + resultado.lineas.joinToString("\n") {
                "${it.alimento.nombre} | ${it.alimento.cantidad} | ${it.alimento.categoria} | reconocido=${it.reconocido}"
            } + "\nTOTAL=${resultado.total}",
        )

        val nombres = resultado.lineas.map { it.alimento.nombre.lowercase() }
        assertTrue("Falta la leche: $nombres", nombres.any { "leche" in it })
        assertTrue("Falta el yogur: $nombres", nombres.any { "yogur" in it })
        assertTrue("Falta el pollo: $nombres", nombres.any { "pollo" in it })
        assertTrue("Faltan las manzanas: $nombres", nombres.any { "manzana" in it })
        assertFalse("No debería incluir la bolsa: $nombres", nombres.any { "bolsa" in it })
        assertFalse("No debería incluir el detergente: $nombres", nombres.any { "detergente" in it })

        val yogur = resultado.lineas.first { "yogur" in it.alimento.nombre.lowercase() }.alimento
        assertEquals("2 uds", yogur.cantidad)
        assertEquals(Categoria.LACTEOS, yogur.categoria)
        assertEquals("17,33 €", resultado.total)
    }
}
