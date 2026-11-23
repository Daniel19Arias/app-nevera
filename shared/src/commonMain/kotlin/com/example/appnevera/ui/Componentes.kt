package com.example.appnevera.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.appnevera.domain.model.Alimento
import kotlin.math.max
import kotlin.math.min

/** Tarjeta blanca con borde fino, como en el prototipo. */
@Composable
internal fun Modifier.tarjeta(radio: Dp = 16.dp): Modifier {
    val c = Nevera.colores
    val forma = RoundedCornerShape(radio)
    return this
        .clip(forma)
        .background(c.surface)
        .border(1.dp, c.line, forma)
}

@Composable
internal fun BadgeDias(dias: Int) {
    val c = Nevera.colores
    val (fondo, texto) = when (urgencia(dias)) {
        Urgencia.PELIGRO -> c.dangerSoft to c.danger
        Urgencia.AVISO -> c.warnSoft to c.warn
        Urgencia.OK -> c.okSoft to c.ok
    }
    Text(
        text = etiquetaDias(dias),
        color = texto,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(CircleShape)
            .background(fondo)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Cuadrado con la inicial del alimento (o su foto, si Open Food Facts la tiene). */
@Composable
internal fun TileAlimento(alimento: Alimento, tamano: Dp = 40.dp) {
    val c = Nevera.colores
    Box(
        modifier = Modifier
            .size(tamano)
            .clip(RoundedCornerShape(12.dp))
            .background(c.soft),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = alimento.nombre.trim().firstOrNull()?.uppercase() ?: "?",
            color = c.brand,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        if (alimento.imagenUrl != null) {
            AsyncImage(
                model = alimento.imagenUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
internal fun TituloSeccion(
    titulo: String,
    icono: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    derecha: @Composable () -> Unit = {},
) {
    val c = Nevera.colores
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(20.dp)) { icono() }
            Text(
                titulo,
                color = c.ink,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f, fill = false).semantics { heading() },
            )
        }
        Spacer(Modifier.width(8.dp))
        derecha()
    }
}

@Composable
internal fun Stepper(
    valor: Int,
    onCambio: (Int) -> Unit,
    minimo: Int = 1,
    maximo: Int = 99,
    sufijo: String = "",
) {
    val c = Nevera.colores
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(c.surface2)
            .border(1.dp, c.line, CircleShape)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BotonRedondo(descripcion = "Menos", onClick = { onCambio(max(minimo, valor - 1)) }) {
            IconoDibujado(Icono.MENOS, c.ink, tamano = 16.dp)
        }
        Text(
            text = "$valor$sufijo",
            color = c.ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 46.dp),
        )
        BotonRedondo(descripcion = "Más", onClick = { onCambio(min(maximo, valor + 1)) }) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = c.ink, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun BotonRedondo(
    descripcion: String,
    onClick: () -> Unit,
    contenido: @Composable () -> Unit,
) {
    val c = Nevera.colores
    // El círculo mide 32 dp, pero el área táctil llega a los 48 dp que pide la accesibilidad
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(32.dp)
            .clip(CircleShape)
            .background(c.surface)
            .border(1.dp, c.line, CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = descripcion },
        contentAlignment = Alignment.Center,
    ) {
        contenido()
    }
}

/**
 * Espacio al final de una lista para que el botón "Escanear" y la barra de abajo no tapen el último
 * elemento. Crece con el tamaño de letra del sistema, porque el botón también crece.
 */
@Composable
internal fun paddingInferiorLista(): Dp =
    160.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 2f)

/**
 * Estado vacío de una pantalla: icono, título, explicación y, si procede, una acción.
 * Es el mismo en todas partes para que "no hay nada" se vea siempre igual.
 */
@Composable
internal fun EstadoVacio(
    titulo: String,
    texto: String,
    modifier: Modifier = Modifier,
    accion: Pair<String, () -> Unit>? = null,
) {
    val c = Nevera.colores
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(72.dp).clip(CircleShape).background(c.soft),
            contentAlignment = Alignment.Center,
        ) {
            IconoDibujado(Icono.NEVERA, c.brand, tamano = 36.dp)
        }
        Spacer(Modifier.height(16.dp))
        Text(titulo, color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(texto, color = c.muted, fontSize = 14.sp, textAlign = TextAlign.Center)
        if (accion != null) {
            Spacer(Modifier.height(20.dp))
            BotonPrimario(accion.first, accion.second, Modifier.fillMaxWidth())
        }
    }
}

/** Vibración corta de confirmación al marcar, consumir o añadir. */
@Composable
internal fun rememberVibrar(): () -> Unit {
    val haptico = androidx.compose.ui.platform.LocalHapticFeedback.current
    return androidx.compose.runtime.remember(haptico) {
        { haptico.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) }
    }
}
