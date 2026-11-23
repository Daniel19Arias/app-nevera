package com.example.appnevera.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.appnevera.domain.compra.pareceComida
import com.example.appnevera.domain.compra.seccionesDeCompra
import com.example.appnevera.domain.model.ItemCompra

/**
 * Lista de la compra a pantalla completa para usarla en la tienda: letra grande, agrupada por
 * secciones y con lo ya cogido tachado al final.
 */
@Composable
fun ModoSuperScreen(
    compra: List<ItemCompra>,
    onAlternar: (String) -> Unit,
    onTerminar: (aNevera: Set<String>) -> Unit,
    onCerrar: () -> Unit,
) {
    val c = Nevera.colores
    // En la tienda no debe apagarse la pantalla
    MantenerPantallaEncendida()
    val pendientes = compra.filter { !it.marcado }
    val cogidos = compra.filter { it.marcado }
    val secciones = remember(pendientes) { seccionesDeCompra(pendientes) }
    var terminando by remember { mutableStateOf(false) }

    if (terminando) {
        DialogoTerminar(
            cogidos = cogidos,
            onConfirmar = { ids -> terminando = false; onTerminar(ids) },
            onCancelar = { terminando = false },
        )
    }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "Cerrar modo súper",
                tint = c.ink,
                modifier = Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onCerrar).padding(10.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("Voy al súper", color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text("${cogidos.size} de ${compra.size} cogidos", color = c.muted, fontSize = 14.sp)
            }
        }

        if (compra.isEmpty()) {
            Text(
                "La lista está vacía.",
                color = c.muted,
                fontSize = 16.sp,
                modifier = Modifier.padding(24.dp),
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            secciones.forEach { seccion ->
                item(key = "t-${seccion.titulo}") {
                    Text(
                        seccion.titulo.uppercase(),
                        color = c.muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(top = 16.dp, bottom = 6.dp),
                    )
                }
                seccion.items.forEach { item ->
                    item(key = item.id) { FilaSuper(item, onAlternar) }
                }
            }
            if (cogidos.isNotEmpty()) {
                item(key = "t-cogidos") {
                    Text(
                        "YA COGIDOS",
                        color = c.muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(top = 24.dp, bottom = 6.dp),
                    )
                }
                cogidos.forEach { item ->
                    item(key = item.id) { FilaSuper(item, onAlternar) }
                }
            }
        }

        if (cogidos.isNotEmpty()) {
            Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)) {
                BotonPrimario(
                    texto = "Terminar la compra (${cogidos.size} cogidos)",
                    onClick = { terminando = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Spacer(Modifier.navigationBarsPadding().height(8.dp))
        }
    }
}

/** Al terminar: elegir qué de lo cogido pasa a la nevera (por defecto, lo que parece comida). */
@Composable
private fun DialogoTerminar(cogidos: List<ItemCompra>, onConfirmar: (Set<String>) -> Unit, onCancelar: () -> Unit) {
    val elegidos = remember { mutableStateListOf<String>().apply { addAll(cogidos.filter { pareceComida(it.nombre) }.map { it.id }) } }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("¿Qué pasa a la nevera?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Se quitan de la lista los ${cogidos.size} cogidos. Marca los que quieres apuntar en tu inventario.", fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                cogidos.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = item.id in elegidos,
                                role = androidx.compose.ui.semantics.Role.Checkbox,
                                onValueChange = { marcado -> if (marcado) elegidos.add(item.id) else elegidos.remove(item.id) },
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = item.id in elegidos, onCheckedChange = null)
                        Spacer(Modifier.width(8.dp))
                        Text(item.nombre, fontSize = 15.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirmar(elegidos.toSet()) }) {
                Text(if (elegidos.isEmpty()) "Solo quitar de la lista" else "Añadir ${elegidos.size} a la nevera")
            }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } },
    )
}

@Composable
private fun FilaSuper(item: ItemCompra, onAlternar: (String) -> Unit) {
    val c = Nevera.colores
    val vibrar = rememberVibrar()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
            .toggleable(
                value = item.marcado,
                role = androidx.compose.ui.semantics.Role.Checkbox,
                onValueChange = { vibrar(); onAlternar(item.id) },
            )
            .padding(vertical = 14.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (item.marcado) c.brand else Color.Transparent)
                .border(2.dp, if (item.marcado) c.brand else c.line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (item.marcado) Icon(Icons.Filled.Check, null, tint = c.brandInk, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(16.dp))
        Text(
            if (item.cantidad > 1) "${item.nombre}  ×${item.cantidad}" else item.nombre,
            color = if (item.marcado) c.muted else c.ink,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            textDecoration = if (item.marcado) TextDecoration.LineThrough else null,
            modifier = Modifier.weight(1f),
        )
    }
}
