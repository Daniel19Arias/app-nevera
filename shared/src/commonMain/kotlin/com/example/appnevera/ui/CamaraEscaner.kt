package com.example.appnevera.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Zona de la vista de cámara que se lee, en fracciones (0..1) del ancho y alto de la vista. */
data class RecorteCamara(val izquierda: Float, val arriba: Float, val derecha: Float, val abajo: Float)

/**
 * Vista previa de la cámara con dos usos:
 *  - Leer códigos de barras (EAN/UPC) de forma continua mientras [activa] sea true.
 *  - Fotografiar un ticket y leer su texto con OCR cada vez que [solicitudCaptura] aumenta.
 *
 * @param linterna enciende o apaga el flash, si el dispositivo lo tiene.
 * @param onCodigoDetectado se llama con el código leído (en el hilo principal).
 * @param solicitudCaptura contador: cuando sube, se hace una foto y se lee el texto.
 * @param leyendoTexto si es true, analiza cada fotograma con OCR y llama a [onTextoVisto] (sin pulsar nada).
 * @param recorte si no es null, el OCR solo lee el texto que cae dentro de esa zona (el recuadro).
 * @param onTicketLeido filas de texto del ticket ya ordenadas, o null si la lectura falló.
 *
 * La implementación depende de la plataforma: CameraX + ML Kit en Android.
 */
@Composable
expect fun CamaraEscaner(
    modifier: Modifier,
    activa: Boolean,
    linterna: Boolean,
    onCodigoDetectado: (String) -> Unit,
    solicitudCaptura: Int,
    onTicketLeido: (List<String>?) -> Unit,
    leyendoTexto: Boolean,
    onTextoVisto: (List<String>) -> Unit,
    recorte: RecorteCamara? = null,
)
