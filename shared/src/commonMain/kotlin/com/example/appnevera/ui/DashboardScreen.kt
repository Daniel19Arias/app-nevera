package com.example.appnevera.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.diasRestantes
import com.example.appnevera.presentation.InventarioUiState
import kotlinx.datetime.LocalDate


@Composable
fun DashboardScreen(
    estado: InventarioUiState,
    onVerTodo: () -> Unit,
    onAlternarCompra: (String) -> Unit,
    onQuitarCompra: (String) -> Unit,
    onCantidadCompra: (String, Int) -> Unit,
    onVaciarComprados: () -> Unit,
    onAnadirSugerencia: (String) -> Unit,
    onModoSuper: () -> Unit,
    nombreHogar: String,
    onAjustes: () -> Unit,
    onEscanear: () -> Unit,
    onAnadirManual: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Nevera.colores
    val proximos = estado.proximosACaducar
    val caducados = estado.alimentos.count { it.diasRestantes(estado.hoy) < 0 }
    val pronto = proximos.size - caducados
    val frescos = estado.alimentos.size - proximos.size
    val pendientes = estado.compra.count { !it.marcado }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = paddingInferiorLista()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(fechaLarga(estado.hoy), color = c.muted, fontSize = 13.sp)
                Text(
                    text = saludo(nombreHogar),
                    color = c.ink,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Text(
                text = "Ajustes",
                color = c.brand,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(c.soft)
                    .clickable(onClick = onAjustes)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }

        if (estado.alimentos.isEmpty() && estado.compra.isEmpty() && !estado.cargando) {
            Bienvenida(onEscanear, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        }

        ResumenNevera(
            total = estado.alimentos.size,
            frescos = frescos,
            pronto = pronto,
            caducados = caducados,
        )

        Spacer(Modifier.height(24.dp))
        TituloSeccion(
            titulo = "A punto de caducar",
            icono = { Icon(Icons.Filled.Notifications, null, tint = c.brand, modifier = Modifier.size(20.dp)) },
            derecha = {
                Row(
                    modifier = Modifier.clickable(onClick = onVerTodo),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Ver todo", color = c.brand, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    Icon(Icons.Filled.KeyboardArrowRight, null, tint = c.brand, modifier = Modifier.size(18.dp))
                }
            },
        )
        Spacer(Modifier.height(12.dp))
        if (proximos.isEmpty()) {
            Text(
                text = "Nada caduca en los próximos días.",
                color = c.muted,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(proximos, key = { it.id }) { alimento ->
                    TarjetaProximo(alimento = alimento, hoy = estado.hoy)
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        TituloSeccion(
            titulo = "Agotado · Comprar",
            icono = { IconoDibujado(Icono.NEVERA, c.brand, tamano = 20.dp) },
            derecha = {
                Text(
                    text = "$pendientes por comprar",
                    maxLines = 1,
                    softWrap = false,
                    color = c.brand,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(c.soft)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            },
        )
        if (estado.compra.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            BotonSecundario(
                "Voy al súper (pantalla completa)",
                onModoSuper,
                Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(12.dp))
        ListaCompra(
            compra = estado.compra,
            onAlternar = onAlternarCompra,
            onQuitar = onQuitarCompra,
            onCantidad = onCantidadCompra,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        AnadirManual(onAnadir = onAnadirManual, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
        val sugerencias = estado.sugerencias
        if (sugerencias.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Suele hacerte falta",
                color = c.ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(8.dp))
            Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().tarjeta()) {
                sugerencias.take(5).forEachIndexed { indice, sug ->
                    if (indice > 0) HorizontalDivider(color = c.line)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAnadirSugerencia(sug.nombre) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(sug.nombre, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (sug.basico) "Básico de casa: no tienes" else "Consumido ${sug.veces} ${if (sug.veces == 1) "vez" else "veces"}",
                                color = c.muted,
                                fontSize = 12.sp,
                            )
                        }
                        Text(
                            text = "+ Añadir",
                            color = c.brand,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.clip(CircleShape).background(c.soft).padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
        val comprados = estado.compra.count { it.marcado }
        if (comprados > 0) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Vaciar comprados ($comprados)",
                color = c.brand,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .clip(CircleShape)
                    .background(c.soft)
                    .clickable(onClick = onVaciarComprados)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun ResumenNevera(total: Int, frescos: Int, pronto: Int, caducados: Int) {
    val c = Nevera.colores
    Column(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .tarjeta()
            .padding(16.dp),
    ) {
        Text(
            text = "EN TU NEVERA",
            color = c.muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.sp,
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "$total",
                color = c.ink,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "productos",
                color = c.muted,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
            )
        }
        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(c.line),
        ) {
            if (frescos > 0) Box(Modifier.weight(frescos.toFloat()).fillMaxHeight().background(c.barOk))
            if (pronto > 0) Box(Modifier.weight(pronto.toFloat()).fillMaxHeight().background(c.barWarn))
            if (caducados > 0) Box(Modifier.weight(caducados.toFloat()).fillMaxHeight().background(c.barDanger))
        }

        Spacer(Modifier.height(12.dp))
        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
        androidx.compose.foundation.layout.FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Leyenda("Frescos", frescos, c.barOk, Modifier)
            Leyenda("Pronto", pronto, c.barWarn, Modifier)
            Leyenda("Caducados", caducados, c.barDanger, Modifier)
        }
    }
}

@Composable
private fun Leyenda(texto: String, cantidad: Int, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    val c = Nevera.colores
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(texto, color = c.muted, fontSize = 12.sp)
        Spacer(Modifier.width(6.dp))
        Text("$cantidad", color = c.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun TarjetaProximo(alimento: Alimento, hoy: LocalDate) {
    val c = Nevera.colores
    val dias = alimento.diasRestantes(hoy)
    val color = when (urgencia(dias)) {
        Urgencia.PELIGRO -> c.barDanger
        Urgencia.AVISO -> c.barWarn
        Urgencia.OK -> c.barOk
    }

    // El ancho crece con el tamaño de letra para que el texto no se apriete
    val escala = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
    Column(Modifier.width(158.dp * escala).tarjeta()) {
        Box(Modifier.fillMaxWidth().height(4.dp).background(color))
        Column(Modifier.padding(14.dp)) {
            BadgeDias(dias)
            Spacer(Modifier.height(12.dp))
            Text(
                text = alimento.nombre,
                color = c.ink,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.SemiBold,
                minLines = 2,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${alimento.categoria.etiqueta} · ${alimento.cantidad}" + if (alimento.sinGluten) " · Sin gluten" else "",
                color = c.muted,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "${if (dias < 0) "Caducó" else "Caduca"} ${fechaCorta(alimento.fechaCaducidad)}",
                color = c.muted,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

/** Primer uso: con la nevera y la lista vacías, explica en tres pasos cómo empezar. */
@Composable
private fun Bienvenida(onEscanear: () -> Unit, modifier: Modifier = Modifier) {
    val c = Nevera.colores
    Column(modifier.fillMaxWidth().tarjeta().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Bienvenido a Frescor", color = c.ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        Text("Para empezar:", color = c.muted, fontSize = 14.sp)
        listOf(
            "1  Escanea el código de un producto o el ticket de la compra.",
            "2  Revisa la fecha de caducidad y dónde lo guardas.",
            "3  Te aviso antes de que caduque y te propongo qué cocinar.",
        ).forEach { Text(it, color = c.ink, fontSize = 14.sp) }
        BotonPrimario("Escanear mi primer alimento", onEscanear, Modifier.fillMaxWidth())
    }
}

/** Campo para apuntar a mano algo que no sale de la nevera ("sal", "papel de cocina"). */
@Composable
private fun AnadirManual(onAnadir: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = Nevera.colores
    var texto by remember { mutableStateOf("") }
    val enviar = {
        if (texto.isNotBlank()) {
            onAnadir(texto)
            texto = ""
        }
    }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = texto,
            onValueChange = { texto = it.take(60) },
            placeholder = { Text("Añadir a la lista (sal, papel…)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { enviar() }),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Añadir",
            color = if (texto.isNotBlank()) c.brand else c.muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .clip(CircleShape)
                .background(c.soft)
                .clickable(enabled = texto.isNotBlank(), onClick = enviar)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun ListaCompra(
    compra: List<com.example.appnevera.domain.model.ItemCompra>,
    onAlternar: (String) -> Unit,
    onQuitar: (String) -> Unit,
    onCantidad: (String, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Nevera.colores
    val vibrar = rememberVibrar()
    Column(modifier.fillMaxWidth().tarjeta()) {
        if (compra.isEmpty()) {
            Text(
                text = "No te falta nada. La nevera está al día.",
                color = c.muted,
                fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth().padding(20.dp),
            )
        }
        compra.forEachIndexed { indice, item ->
            if (indice > 0) HorizontalDivider(color = c.line)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = item.marcado,
                        role = androidx.compose.ui.semantics.Role.Checkbox,
                        onValueChange = { vibrar(); onAlternar(item.id) },
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (item.marcado) c.brand else androidx.compose.ui.graphics.Color.Transparent)
                        .border(2.dp, if (item.marcado) c.brand else c.line, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (item.marcado) {
                        Icon(Icons.Filled.Check, null, tint = c.brandInk, modifier = Modifier.size(14.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = item.nombre,
                        color = if (item.marcado) c.muted else c.ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (item.marcado) TextDecoration.LineThrough else null,
                    )
                    Text(item.nota, color = c.muted, fontSize = 12.sp)
                    if (!item.marcado) {
                        Spacer(Modifier.height(6.dp))
                        Stepper(item.cantidad, { onCantidad(item.id, it) })
                    }
                }
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Quitar de la lista",
                    tint = c.muted,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { onQuitar(item.id) }
                        .padding(6.dp),
                )
            }
        }
    }
}
