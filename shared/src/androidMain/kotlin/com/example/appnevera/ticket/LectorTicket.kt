package com.example.appnevera.ticket

import android.graphics.Bitmap
import com.example.appnevera.domain.ticket.LineaOcr
import com.example.appnevera.domain.ticket.agruparEnFilas
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * Lee el texto de una imagen y lo devuelve ordenado por filas (ver [agruparEnFilas]).
 * [alTerminar] recibe null si el OCR falla. Se llama en el hilo principal.
 */
internal fun reconocerFilas(
    imagen: InputImage,
    reconocedor: TextRecognizer,
    filtro: ((LineaOcr) -> Boolean)? = null,
    alTerminar: (List<String>?) -> Unit,
) {
    reconocedor.process(imagen)
        .addOnSuccessListener { texto ->
            val lineas = texto.textBlocks
                .flatMap { it.lines }
                .mapNotNull { linea ->
                    linea.boundingBox?.let {
                        val esquinas = linea.cornerPoints
                        val pendiente = if (esquinas != null && esquinas.size >= 2 && esquinas[1].x != esquinas[0].x) {
                            (esquinas[1].y - esquinas[0].y).toFloat() / (esquinas[1].x - esquinas[0].x)
                        } else 0f
                        LineaOcr(linea.text, it.left, it.top, it.right, it.bottom, pendiente)
                    }
                }
                .filter { filtro == null || filtro(it) }
            alTerminar(agruparEnFilas(lineas))
        }
        .addOnFailureListener { alTerminar(null) }
}

/** Versión para un [Bitmap] (pruebas y futuras importaciones desde la galería). */
fun reconocerFilasTicket(bitmap: Bitmap, alTerminar: (List<String>?) -> Unit) {
    val reconocedor = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    reconocerFilas(InputImage.fromBitmap(bitmap, 0), reconocedor) { filas ->
        reconocedor.close()
        alTerminar(filas)
    }
}
