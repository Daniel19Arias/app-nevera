package com.example.appnevera.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.DatosAlimento
import com.example.appnevera.domain.model.DIAS_SOBRAS_POR_DEFECTO
import com.example.appnevera.domain.model.Ubicacion
import com.example.appnevera.domain.model.claveUbicacion
import com.example.appnevera.domain.model.coincideBusqueda
import com.example.appnevera.domain.model.diasRestantes
import com.example.appnevera.domain.model.unidades
import com.example.appnevera.presentation.InventarioUiState

@Composable
fun InventarioScreen(
    estado: InventarioUiState,
    onConsumir: (id: String, reponer: Boolean, unidades: Int) -> Unit,
    onLeerFecha: (Alimento) -> Unit,
    onMover: (Alimento, Ubicacion) -> Unit,
    onAbrir: (Alimento) -> Unit,
    onConfirmarFecha: (Alimento) -> Unit,
    onEditar: (Alimento, DatosAlimento) -> Unit,
    onBasico: (Alimento) -> Unit,
    onAnadirSobras: (nombre: String, dias: Int) -> Unit,
    onEscanear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Nevera.colores
    var filtro by remember { mutableStateOf<Categoria?>(null) }
    var sitio by remember { mutableStateOf<Ubicacion?>(null) }
    var abierto by remember { mutableStateOf<String?>(null) }
    var consulta by remember { mutableStateOf("") }
    var apuntandoSobras by remember { mutableStateOf(false) }
    var soloSinFecha by remember { mutableStateOf(false) }
    var editando by remember { mutableStateOf<Alimento?>(null) }

    editando?.let { alimento ->
        DialogoAlimento(
            titulo = "Editar producto",
            textoGuardar = "Guardar",
            inicial = DatosAlimento(alimento.nombre, alimento.unidades(), alimento.categoria),
            onGuardar = { datos ->
                onEditar(alimento, datos)
                editando = null
            },
            onCancelar = { editando = null },
        )
    }
    if (apuntandoSobras) {
        DialogoSobras(
            onGuardar = { nombre, dias ->
                onAnadirSobras(nombre, dias)
                apuntandoSobras = false
            },
            onCancelar = { apuntandoSobras = false },
        )
    }

    val grupos = remember(estado.alimentos, sitio, consulta, soloSinFecha) {
        estado.alimentos
            .filter { sitio == null || it.ubicacion == sitio }
            .filter { !soloSinFecha || !it.fechaLeida }
            .filter { coincideBusqueda(it.nombre, consulta) }
            .groupBy { it.categoria }
            .map { (categoria, lista) -> categoria to lista.sortedBy { it.fechaCaducidad } }
            .sortedBy { (_, lista) -> lista.first().fechaCaducidad }
    }
    val filtroActivo = filtro?.takeIf { f -> grupos.any { it.first == f } }
    val visibles = if (filtroActivo == null) grupos else grupos.filter { it.first == filtroActivo }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = paddingInferiorLista()),
    ) {
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Inventario",
                        color = c.ink,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "+ Sobras",
                        color = c.brand,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.soft)
                            .clickable { apuntandoSobras = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
                Text(
                    text = "${estado.alimentos.size} productos · ordenados por caducidad",
                    color = c.muted,
                    fontSize = 13.sp,
                )
            }
        }

        item {
            OutlinedTextField(
                value = consulta,
                onValueChange = { consulta = it.take(40) },
                placeholder = { Text("Buscar producto") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (consulta.isNotEmpty()) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Borrar búsqueda",
                            modifier = Modifier.clip(CircleShape).clickable { consulta = "" }.padding(4.dp),
                        )
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
            )
            Row(
                modifier = Modifier
                    .padding(top = 4.dp, bottom = 8.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Chip("Todo", seleccionado = sitio == null) { sitio = null }
                val sinFecha = estado.alimentos.count { !it.fechaLeida }
                if (sinFecha > 0 || soloSinFecha) {
                    Chip("Sin fecha leída ($sinFecha)", seleccionado = soloSinFecha) { soloSinFecha = !soloSinFecha }
                }
                Ubicacion.entries.forEach { u ->
                    val n = estado.alimentos.count { it.ubicacion == u }
                    Chip("${u.etiqueta} ($n)", seleccionado = sitio == u) { sitio = u }
                }
            }
            Row(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Chip("Todos", seleccionado = filtroActivo == null) { filtro = null }
                grupos.forEach { (categoria, _) ->
                    Chip(categoria.etiqueta, seleccionado = filtroActivo == categoria) { filtro = categoria }
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        if (estado.alimentos.isEmpty()) {
            item {
                // Mientras llegan los datos no se dice "vacía": parpadearía antes de mostrar los alimentos
                if (estado.cargando) {
                    Text(
                        "Cargando tu nevera…",
                        color = c.muted,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 32.dp),
                    )
                } else {
                    EstadoVacio(
                        titulo = "Tu nevera está vacía",
                        texto = "Escanea un código de barras o un ticket para empezar.",
                        accion = "Escanear alimento" to onEscanear,
                    )
                }
            }
        }

        if (visibles.isEmpty() && estado.alimentos.isNotEmpty()) {
            item {
                Text(
                    text = if (consulta.isNotBlank()) {
                        "Ningún producto coincide con «${consulta.trim()}»."
                    } else {
                        "No hay productos en ${sitio?.etiqueta?.lowercase() ?: "esta vista"}."
                    },
                    color = c.muted,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                )
            }
        }

        items(visibles, key = { it.first.name }) { (categoria, lista) ->
            Column(Modifier.padding(bottom = 24.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(categoria.etiqueta, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${lista.size}",
                            color = c.muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                    Row {
                        Text("Primero: ", color = c.muted, fontSize = 12.sp)
                        Text(
                            text = etiquetaDias(lista.first().diasRestantes(estado.hoy)),
                            color = c.ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().tarjeta()) {
                    lista.forEachIndexed { indice, alimento ->
                        if (indice > 0) HorizontalDivider(color = c.line)
                        FilaAlimento(
                            alimento = alimento,
                            estado = estado,
                            abierto = abierto == alimento.id,
                            onClick = { abierto = if (abierto == alimento.id) null else alimento.id },
                            onConsumir = { reponer, unidades ->
                                abierto = null
                                onConsumir(alimento.id, reponer, unidades)
                            },
                            onLeerFecha = {
                                abierto = null
                                onLeerFecha(alimento)
                            },
                            onMover = { ubicacion -> onMover(alimento, ubicacion) },
                            onAbrir = {
                                abierto = null
                                onAbrir(alimento)
                            },
                            onConfirmarFecha = {
                                abierto = null
                                onConfirmarFecha(alimento)
                            },
                            onEditar = {
                                abierto = null
                                editando = alimento
                            },
                            esBasico = estado.basicos.any { claveUbicacion(it) == claveUbicacion(alimento.nombre) },
                            onBasico = { onBasico(alimento) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun Chip(texto: String, seleccionado: Boolean, onClick: () -> Unit) {
    val c = Nevera.colores
    Text(
        text = texto,
        color = if (seleccionado) c.brandInk else c.ink,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (seleccionado) c.brand else c.surface)
            .border(1.dp, if (seleccionado) c.brand else c.line, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun FilaAlimento(
    alimento: Alimento,
    estado: InventarioUiState,
    abierto: Boolean,
    onClick: () -> Unit,
    onConsumir: (reponer: Boolean, unidades: Int) -> Unit,
    onLeerFecha: () -> Unit,
    onMover: (Ubicacion) -> Unit,
    onAbrir: () -> Unit,
    onConfirmarFecha: () -> Unit,
    onEditar: () -> Unit,
    esBasico: Boolean,
    onBasico: () -> Unit,
) {
    val c = Nevera.colores
    val dias = alimento.diasRestantes(estado.hoy)
    val vibrar = rememberVibrar()
    val total = alimento.unidades()
    var aConsumir by remember(alimento.id, total) { mutableIntStateOf(total) }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TileAlimento(alimento)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = alimento.nombre + if (total > 1) " x$total" else "",
                    color = c.ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${alimento.cantidad} · ${fechaCorta(alimento.fechaCaducidad)}" +
                        (if (alimento.ubicacion != Ubicacion.NEVERA) " · ${alimento.ubicacion.etiqueta}" else "") +
                        if (alimento.sinGluten) " · Sin gluten" else "",
                    color = c.muted,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
            Spacer(Modifier.width(8.dp))
            BadgeDias(dias)
        }

        AnimatedVisibility(visible = abierto) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.surface2)
                    .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
            if (total > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Unidades", color = c.muted, fontSize = 13.sp)
                    Stepper(aConsumir, { aConsumir = it }, minimo = 1, maximo = total)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotonAccion(
                    texto = "Consumido",
                    colorTexto = c.brandInk,
                    fondo = c.brand,
                    borde = null,
                    modifier = Modifier.weight(1f),
                ) { vibrar(); onConsumir(true, aConsumir) }
                BotonAccion(
                    texto = "Tirar",
                    colorTexto = c.danger,
                    fondo = c.surface,
                    borde = c.line,
                    modifier = Modifier.weight(1f),
                ) { vibrar(); onConsumir(false, aConsumir) }
            }
            Column(Modifier.fillMaxWidth()) {
                Text("Guardado en", color = c.muted, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                SelectorUbicacion(alimento.ubicacion, onMover)
            }
            if (!alimento.fechaLeida) {
                BotonAccion(
                    texto = "La fecha estimada es correcta",
                    colorTexto = c.ink,
                    fondo = c.surface,
                    borde = c.line,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onConfirmarFecha,
                )
            }
            BotonAccion(
                texto = if (esBasico) "★ Siempre en casa (quitar)" else "☆ Marcar como siempre en casa",
                colorTexto = c.ink,
                fondo = c.surface,
                borde = c.line,
                modifier = Modifier.fillMaxWidth(),
                onClick = onBasico,
            )
            BotonAccion(
                texto = "Editar nombre, unidades o categoría",
                colorTexto = c.ink,
                fondo = c.surface,
                borde = c.line,
                modifier = Modifier.fillMaxWidth(),
                onClick = onEditar,
            )
            BotonAccion(
                texto = "Marcar como abierto (caduca antes)",
                colorTexto = c.ink,
                fondo = c.surface,
                borde = c.line,
                modifier = Modifier.fillMaxWidth(),
                onClick = onAbrir,
            )
            BotonAccion(
                texto = "Volver a leer la fecha de caducidad",
                colorTexto = c.ink,
                fondo = c.surface,
                borde = c.line,
                modifier = Modifier.fillMaxWidth(),
                onClick = onLeerFecha,
            )
            }
        }
    }
}

/** Pide el nombre y cuántos días aguantan unas sobras cocinadas. */
@Composable
private fun DialogoSobras(onGuardar: (String, Int) -> Unit, onCancelar: () -> Unit) {
    var nombre by remember { mutableStateOf("") }
    var dias by remember { mutableIntStateOf(DIAS_SOBRAS_POR_DEFECTO) }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Apuntar sobras") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it.take(50) },
                    placeholder = { Text("Qué sobra (lentejas, tortilla…)") },
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 3, 5).forEach { d ->
                        Chip(if (d == 1) "1 día" else "$d días", seleccionado = dias == d) { dias = d }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onGuardar(nombre, dias) }, enabled = nombre.isNotBlank()) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } },
    )
}

@Composable
private fun BotonAccion(
    texto: String,
    colorTexto: androidx.compose.ui.graphics.Color,
    fondo: androidx.compose.ui.graphics.Color,
    borde: androidx.compose.ui.graphics.Color?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val forma = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .clip(forma)
            .background(fondo)
            .then(if (borde != null) Modifier.border(1.dp, borde, forma) else Modifier)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(texto, color = colorTexto, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
