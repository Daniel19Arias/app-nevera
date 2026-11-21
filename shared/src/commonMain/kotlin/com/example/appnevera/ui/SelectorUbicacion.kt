package com.example.appnevera.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.appnevera.domain.model.Ubicacion

/** Tres botones (Nevera · Congelador · Despensa) para elegir dónde se guarda un alimento. */
@Composable
internal fun SelectorUbicacion(
    actual: Ubicacion,
    onElegir: (Ubicacion) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Nevera.colores
    // Ocupa todo el ancho disponible y reparte por igual: ningún nombre se corta ni salta de línea
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Ubicacion.entries.forEach { u ->
            val seleccionada = u == actual
            Text(
                text = u.etiqueta,
                color = if (seleccionada) c.brandInk else c.ink,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (seleccionada) c.brand else c.soft)
                    .clickable { onElegir(u) }
                    .padding(horizontal = 4.dp, vertical = 8.dp),
            )
        }
    }
}
