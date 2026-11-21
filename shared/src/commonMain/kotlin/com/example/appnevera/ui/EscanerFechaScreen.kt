package com.example.appnevera.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.appnevera.domain.caducidad.ParserFechaCaducidad
import com.example.appnevera.domain.model.Alimento
import kotlinx.datetime.LocalDate

/**
 * Vuelve a leer con la cámara la fecha de caducidad de un alimento que ya está en la nevera.
 * La fecha leída no se guarda sola: se enseña para confirmarla ([onGuardar]) o repetir la lectura.
 */
@Composable
fun EscanerFechaScreen(
    alimento: Alimento,
    hoy: LocalDate,
    onGuardar: (LocalDate) -> Unit,
    onCerrar: () -> Unit,
) {
    val c = Nevera.colores
    var leida by remember { mutableStateOf<LocalDate?>(null) }
    // Último texto que vio el OCR: ayuda a entender por qué no se lee una fecha
    var vistas by remember { mutableStateOf<List<String>>(emptyList()) }
    val fecha = leida

    BoxWithConstraints(Modifier.fillMaxSize().background(FONDO_CAMARA)) {
        val anchoMarco = 300.dp
        val altoMarco = 150.dp
        val centroY = maxHeight * 0.38f

        CamaraEscaner(
            modifier = Modifier.fillMaxSize(),
            activa = false,
            linterna = false,
            onCodigoDetectado = {},
            solicitudCaptura = 0,
            onTicketLeido = {},
            leyendoTexto = fecha == null,
            onTextoVisto = { filas ->
                if (leida == null) {
                    vistas = filas.takeLast(4)
                    ParserFechaCaducidad.buscar(filas, hoy)?.let { leida = it }
                }
            },
            recorte = RecorteCamara(
                izquierda = (1f - anchoMarco / maxWidth) / 2f,
                arriba = (centroY - altoMarco / 2) / maxHeight,
                derecha = (1f + anchoMarco / maxWidth) / 2f,
                abajo = (centroY + altoMarco / 2) / maxHeight,
            ),
        )

        Text(
            text = "Fecha de caducidad de ${alimento.nombre}",
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = centroY - altoMarco / 2)
                .size(anchoMarco, altoMarco),
        ) {
            MarcoEscaneo(
                colorMarco = if (fecha != null) c.mint else Color.White.copy(alpha = 0.9f),
                escaneando = fecha == null,
                colorLinea = c.mint,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(c.surface, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .navigationBarsPadding()
                .padding(20.dp),
        ) {
            if (fecha == null) {
                Text("Enfoca la fecha: se lee sola", color = c.muted, fontSize = 14.sp)
                if (vistas.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Leído: " + vistas.joinToString(" | "),
                        color = c.muted,
                        fontSize = 11.sp,
                        maxLines = 2,
                    )
                }
                Spacer(Modifier.height(14.dp))
                BotonSecundario("Cancelar", onCerrar, Modifier.fillMaxWidth())
            } else {
                Text(
                    "Fecha leída: ${fechaLarga(fecha)}",
                    color = c.ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Antes: ${fechaLarga(alimento.fechaCaducidad)}",
                    color = c.muted,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BotonSecundario("Repetir", { leida = null })
                    BotonPrimario("Guardar fecha", { onGuardar(fecha) }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                BotonSecundario("Cancelar", onCerrar, Modifier.fillMaxWidth())
            }
        }
    }
}
