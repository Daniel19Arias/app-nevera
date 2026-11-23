package com.example.appnevera.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.appnevera.domain.model.diasRestantes
import com.example.appnevera.domain.recetas.CATALOGO_RECETAS
import com.example.appnevera.domain.recetas.RecetaSugerida
import com.example.appnevera.domain.recetas.sugerirRecetas
import com.example.appnevera.presentation.InventarioUiState

/** Recetas que se pueden hacer con lo que hay en la nevera, empezando por lo que caduca antes. */
@Composable
fun RecetasScreen(
    estado: InventarioUiState,
    onAnadirFaltan: (RecetaSugerida) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Nevera.colores
    val sugeridas = remember(estado.alimentos, estado.hoy) {
        sugerirRecetas(CATALOGO_RECETAS, estado.alimentos, estado.hoy)
    }
    var abierta by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = paddingInferiorLista()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text("Recetas", color = c.ink, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    "Con lo que tienes, gastando primero lo que caduca antes.",
                    color = c.muted,
                    fontSize = 14.sp,
                )
            }
        }
        if (sugeridas.isEmpty()) {
            item {
                if (estado.alimentos.isEmpty() && estado.cargando) {
                    Text("Cargando…", color = c.muted, fontSize = 14.sp, modifier = Modifier.padding(20.dp))
                } else {
                    EstadoVacio(
                        titulo = if (estado.alimentos.isEmpty()) "Aún no hay nada que cocinar" else "Sin recetas por ahora",
                        texto = if (estado.alimentos.isEmpty()) {
                            "Añade alimentos a la nevera y te propongo qué cocinar con lo que caduca antes."
                        } else {
                            "No encuentro recetas con lo que tienes ahora. Prueba cuando añadas más alimentos."
                        },
                    )
                }
            }
        }
        items(sugeridas, key = { it.receta.nombre }) { sug ->
            TarjetaReceta(
                sug = sug,
                hoy = estado.hoy,
                abierta = abierta == sug.receta.nombre,
                onAlternar = { abierta = if (abierta == sug.receta.nombre) null else sug.receta.nombre },
                onAnadirFaltan = { onAnadirFaltan(sug) },
            )
        }
    }
}

@Composable
private fun TarjetaReceta(
    sug: RecetaSugerida,
    hoy: kotlinx.datetime.LocalDate,
    abierta: Boolean,
    onAlternar: () -> Unit,
    onAnadirFaltan: () -> Unit,
) {
    val c = Nevera.colores
    Column(Modifier.fillMaxWidth().tarjeta().clickable(onClick = onAlternar).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                sug.receta.nombre,
                color = c.ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Text(
                "${sug.receta.minutos} min",
                color = c.muted,
                fontSize = 12.sp,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.clip(CircleShape).background(c.soft).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        val usa = sug.usa.joinToString(", ") { a ->
            val d = a.diasRestantes(hoy)
            when {
                d < 0 -> "${a.nombre} (caducado)"
                d == 0 -> "${a.nombre} (caduca hoy)"
                d <= 3 -> "${a.nombre} (caduca en $d ${if (d == 1) "día" else "días"})"
                else -> a.nombre
            }
        }
        Text("Usas: $usa", color = if (sug.urgentes > 0) c.warn else c.ink, fontSize = 13.sp)
        Text(
            text = if (sug.faltan.isEmpty()) "Tienes todo" else "Te falta: ${sug.faltan.joinToString(", ") { it.texto }}",
            color = if (sug.faltan.isEmpty()) c.ok else c.muted,
            fontSize = 13.sp,
        )
        if (sug.faltan.isNotEmpty()) {
            Text(
                text = "Añadir lo que falta a la compra",
                color = c.brand,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .clip(CircleShape)
                    .background(c.soft)
                    .clickable(onClick = onAnadirFaltan)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        if (abierta) {
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = c.line)
            Spacer(Modifier.height(12.dp))
            Text("Ingredientes", color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            sug.receta.ingredientes.forEach {
                Text("• ${it.texto}", color = c.muted, fontSize = 13.sp)
            }
            Spacer(Modifier.height(10.dp))
            Text("Preparación", color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            sug.receta.pasos.forEachIndexed { i, paso ->
                Text("${i + 1}. $paso", color = c.muted, fontSize = 13.sp)
            }
        } else {
            Text("Ver receta", color = c.brand, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
        }
    }
}
