package com.example.appnevera.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Iconos del prototipo que no existen en material-icons-core, dibujados sobre una rejilla de 24 px. */
internal enum class Icono { ESCANER, NEVERA, BARRAS, TICKET, RAYO, MENOS, OLLA }

@Composable
internal fun IconoDibujado(
    icono: Icono,
    tint: Color,
    modifier: Modifier = Modifier,
    tamano: Dp = 24.dp,
) {
    Canvas(modifier.size(tamano)) {
        val s = size.width / 24f
        val trazo = 2f * s
        val estilo = Stroke(width = trazo, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p = Path()

        fun mv(x: Float, y: Float) = p.moveTo(x * s, y * s)
        fun ln(x: Float, y: Float) = p.lineTo(x * s, y * s)
        fun q(cx: Float, cy: Float, x: Float, y: Float) = p.quadraticTo(cx * s, cy * s, x * s, y * s)
        fun linea(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(
            color = tint,
            start = Offset(x1 * s, y1 * s),
            end = Offset(x2 * s, y2 * s),
            strokeWidth = trazo,
            cap = StrokeCap.Round,
        )

        when (icono) {
            Icono.ESCANER -> {
                mv(4f, 8f); ln(4f, 6f); q(4f, 4f, 6f, 4f); ln(8f, 4f)
                mv(16f, 4f); ln(18f, 4f); q(20f, 4f, 20f, 6f); ln(20f, 8f)
                mv(20f, 16f); ln(20f, 18f); q(20f, 20f, 18f, 20f); ln(16f, 20f)
                mv(8f, 20f); ln(6f, 20f); q(4f, 20f, 4f, 18f); ln(4f, 16f)
                drawPath(p, tint, style = estilo)
                linea(7f, 12f, 17f, 12f)
            }
            Icono.NEVERA -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(5f * s, 2.5f * s),
                    size = Size(14f * s, 19f * s),
                    cornerRadius = CornerRadius(3f * s),
                    style = estilo,
                )
                linea(5f, 10.5f, 19f, 10.5f)
                linea(9f, 6f, 9f, 7.5f)
                linea(9f, 13.5f, 9f, 16f)
            }
            Icono.BARRAS -> listOf(4f, 8f, 12f, 16f, 20f).forEach { x -> linea(x, 6f, x, 18f) }
            Icono.TICKET -> {
                mv(6f, 3f); ln(18f, 3f); ln(18f, 21f); ln(15f, 19f); ln(12f, 21f)
                ln(9f, 19f); ln(6f, 21f); p.close()
                drawPath(p, tint, style = estilo)
                linea(9f, 8f, 15f, 8f)
                linea(9f, 12f, 15f, 12f)
            }
            Icono.RAYO -> {
                mv(13f, 3f); ln(5f, 13f); ln(11f, 13f); ln(10f, 21f); ln(18f, 11f); ln(12f, 11f); p.close()
                drawPath(p, tint, style = estilo)
            }
            Icono.MENOS -> linea(5f, 12f, 19f, 12f)
            Icono.OLLA -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(5f * s, 10f * s),
                    size = Size(14f * s, 9f * s),
                    cornerRadius = CornerRadius(3f * s),
                    style = estilo,
                )
                linea(3f, 12f, 5f, 12f)
                linea(19f, 12f, 21f, 12f)
                linea(9f, 5f, 9f, 7.5f)
                linea(15f, 5f, 15f, 7.5f)
            }
        }
    }
}
