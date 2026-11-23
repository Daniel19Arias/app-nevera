package com.example.appnevera.ui

import androidx.compose.foundation.background
import com.example.appnevera.domain.recetas.DIAS_SEMANA
import androidx.compose.foundation.layout.width
import com.example.appnevera.domain.recetas.recetaPropiaDeFormulario
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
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
import com.example.appnevera.domain.recetas.RecetaPropia
import com.example.appnevera.domain.recetas.RecetaSugerida
import com.example.appnevera.domain.recetas.aReceta
import com.example.appnevera.domain.recetas.evaluarReceta
import com.example.appnevera.domain.recetas.recetasFavoritas
import com.example.appnevera.domain.recetas.sugerirRecetas
import com.example.appnevera.presentation.InventarioUiState

/** Recetas que se pueden hacer con lo que hay en la nevera, empezando por lo que caduca antes. */
@Composable
fun RecetasScreen(
    estado: InventarioUiState,
    onAnadirFaltan: (RecetaSugerida) -> Unit,
    onFavorita: (String) -> Unit,
    onCocinar: (RecetaSugerida) -> Unit,
    propias: List<RecetaPropia>,
    onGuardarPropia: (RecetaPropia) -> Unit,
    onEliminarPropia: (String) -> Unit,
    plan: Map<Int, String>,
    onPlanificar: (Int, String?) -> Unit,
    onAnadirPlan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Nevera.colores
    val nombresPropios = remember(propias) { propias.map { it.nombre }.toSet() }
    val sugeridas = remember(estado.alimentos, estado.hoy) {
        sugerirRecetas(CATALOGO_RECETAS, estado.alimentos, estado.hoy)
    }
    val favoritas = remember(estado.alimentos, estado.hoy, estado.recetasFavoritas, propias) {
        recetasFavoritas(CATALOGO_RECETAS, estado.recetasFavoritas, estado.alimentos, estado.hoy)
    }
    // Mis recetas: todas las escritas por el usuario, con lo que tiene y lo que le falta
    val mias = remember(propias, estado.alimentos, estado.hoy) {
        propias.map { evaluarReceta(it.aReceta(), estado.alimentos, estado.hoy) }
    }
    // Las favoritas y las propias ya salen arriba: no se repiten en la lista de sugerencias
    val sugeridasSinFavoritas = sugeridas.filter { it.receta.nombre !in estado.recetasFavoritas }
    var eligiendoDia by remember { mutableStateOf<Int?>(null) }
    var creando by remember { mutableStateOf(false) }
    var eliminando by remember { mutableStateOf<String?>(null) }
    var abierta by remember { mutableStateOf<String?>(null) }
    var cocinando by remember { mutableStateOf<RecetaSugerida?>(null) }

    eligiendoDia?.let { dia ->
        val nombres = remember(propias) { CATALOGO_RECETAS.map { it.nombre } + propias.map { it.nombre } }
        AlertDialog(
            onDismissRequest = { eligiendoDia = null },
            title = { Text("${DIAS_SEMANA[dia - 1]}: ¿qué cocinas?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    nombres.forEach { n ->
                        TextButton(onClick = { onPlanificar(dia, n); eligiendoDia = null }) { Text(n) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { onPlanificar(dia, null); eligiendoDia = null }) { Text("Dejar libre") } },
            dismissButton = { TextButton(onClick = { eligiendoDia = null }) { Text("Cancelar") } },
        )
    }

    if (creando) {
        DialogoReceta(
            onGuardar = { onGuardarPropia(it); creando = false },
            onCancelar = { creando = false },
        )
    }
    eliminando?.let { nombre ->
        AlertDialog(
            onDismissRequest = { eliminando = null },
            title = { Text("¿Eliminar \"$nombre\"?") },
            text = { Text("Se borra de tus recetas. No se puede deshacer.") },
            confirmButton = { TextButton(onClick = { onEliminarPropia(nombre); eliminando = null }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { eliminando = null }) { Text("Cancelar") } },
        )
    }

    cocinando?.let { sug ->
        AlertDialog(
            onDismissRequest = { cocinando = null },
            title = { Text("¿Has cocinado ${sug.receta.nombre}?") },
            text = {
                Text(
                    "Se gasta una unidad de: ${sug.usa.joinToString(", ") { it.nombre }}. " +
                        "Si solo quedaba una, se retira de la nevera. Se apunta como consumido.",
                )
            },
            confirmButton = { TextButton(onClick = { onCocinar(sug); cocinando = null }) { Text("Sí, descontar") } },
            dismissButton = { TextButton(onClick = { cocinando = null }) { Text("Cancelar") } },
        )
    }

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
        item {
            Text(
                text = "＋ Crear mi receta",
                color = c.brand,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(CircleShape).background(c.soft).clickable { creando = true }.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
        item {
            Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Plan de la semana", color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                DIAS_SEMANA.forEachIndexed { i, nombreDia ->
                    val dia = i + 1
                    Row(
                        Modifier.fillMaxWidth().clip(CircleShape).clickable { eligiendoDia = dia }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(nombreDia, color = c.muted, fontSize = 13.sp, modifier = Modifier.width(96.dp))
                        Text(
                            plan[dia] ?: "＋ Elegir receta",
                            color = if (plan[dia] != null) c.ink else c.brand,
                            fontSize = 14.sp,
                            fontWeight = if (plan[dia] != null) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
                if (plan.isNotEmpty()) {
                    Text(
                        text = "Añadir a la compra lo que falta del plan",
                        color = c.brand,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp).clip(CircleShape).background(c.soft).clickable(onClick = onAnadirPlan).padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
        if (mias.isNotEmpty()) {
            item { Text("Mis recetas", color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            items(mias, key = { "mia-${it.receta.nombre}" }) { sug ->
                val id = "mia-${sug.receta.nombre}"
                TarjetaReceta(
                    sug = sug,
                    hoy = estado.hoy,
                    abierta = abierta == id,
                    favorita = sug.receta.nombre in estado.recetasFavoritas,
                    onAlternar = { abierta = if (abierta == id) null else id },
                    onAnadirFaltan = { onAnadirFaltan(sug) },
                    onFavorita = { onFavorita(sug.receta.nombre) },
                    onCocinar = { cocinando = sug },
                    onEliminar = { eliminando = sug.receta.nombre },
                )
            }
        }
        if (favoritas.any { it.receta.nombre !in nombresPropios }) {
            item {
                Text("Mis favoritas", color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            items(favoritas.filter { it.receta.nombre !in nombresPropios }, key = { "fav-${it.receta.nombre}" }) { sug ->
                TarjetaReceta(
                    sug = sug,
                    hoy = estado.hoy,
                    abierta = abierta == "fav-${sug.receta.nombre}",
                    favorita = true,
                    onAlternar = { abierta = if (abierta == "fav-${sug.receta.nombre}") null else "fav-${sug.receta.nombre}" },
                    onAnadirFaltan = { onAnadirFaltan(sug) },
                    onFavorita = { onFavorita(sug.receta.nombre) },
                    onCocinar = { cocinando = sug },
                )
            }
            item {
                Text("Con lo que caduca", color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (sugeridasSinFavoritas.isEmpty() && favoritas.isEmpty() && mias.isEmpty()) {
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
        items(sugeridasSinFavoritas, key = { it.receta.nombre }) { sug ->
            TarjetaReceta(
                sug = sug,
                hoy = estado.hoy,
                abierta = abierta == sug.receta.nombre,
                favorita = false,
                onAlternar = { abierta = if (abierta == sug.receta.nombre) null else sug.receta.nombre },
                onAnadirFaltan = { onAnadirFaltan(sug) },
                onFavorita = { onFavorita(sug.receta.nombre) },
                onCocinar = { cocinando = sug },
            )
        }
    }
}

@Composable
private fun TarjetaReceta(
    sug: RecetaSugerida,
    hoy: kotlinx.datetime.LocalDate,
    abierta: Boolean,
    favorita: Boolean,
    onAlternar: () -> Unit,
    onAnadirFaltan: () -> Unit,
    onFavorita: () -> Unit,
    onCocinar: () -> Unit,
    onEliminar: (() -> Unit)? = null,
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
                text = if (favorita) "★" else "☆",
                color = if (favorita) c.warn else c.muted,
                fontSize = 20.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onFavorita)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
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
        if (sug.faltan.isEmpty() && sug.usa.isNotEmpty()) {
            Text(
                text = "La he cocinado",
                color = c.brandInk,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .clip(CircleShape)
                    .background(c.brand)
                    .clickable(onClick = onCocinar)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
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
            if (onEliminar != null) {
                Text(
                    "Eliminar receta",
                    color = c.danger,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 12.dp).clip(CircleShape).clickable(onClick = onEliminar).padding(vertical = 8.dp, horizontal = 4.dp),
                )
            }
        } else {
            Text("Ver receta", color = c.brand, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** Formulario para escribir una receta propia: ingredientes y pasos, uno por línea. */
@Composable
private fun DialogoReceta(onGuardar: (RecetaPropia) -> Unit, onCancelar: () -> Unit) {
    var nombre by remember { mutableStateOf("") }
    var minutos by remember { mutableStateOf("30") }
    var ingredientes by remember { mutableStateOf("") }
    var pasos by remember { mutableStateOf("") }
    val receta = recetaPropiaDeFormulario(nombre, minutos, ingredientes, pasos)
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Mi receta") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nombre, { nombre = it.take(60) }, label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    minutos, { minutos = it.filter(Char::isDigit).take(3) }, label = { Text("Minutos") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    ingredientes, { ingredientes = it }, label = { Text("Ingredientes (uno por línea)") },
                    minLines = 3, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    pasos, { pasos = it }, label = { Text("Pasos (uno por línea)") },
                    minLines = 3, modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { receta?.let(onGuardar) }, enabled = receta != null) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } },
    )
}
