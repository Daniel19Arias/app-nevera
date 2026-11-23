package com.example.appnevera.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.appnevera.domain.gastos.EstadoPresupuesto
import com.example.appnevera.domain.gastos.estadoPresupuesto
import com.example.appnevera.domain.gastos.formatearEuros
import com.example.appnevera.domain.gastos.gastoPorCategoria
import com.example.appnevera.domain.gastos.importeTiradoDe
import com.example.appnevera.domain.gastos.mesAnterior
import com.example.appnevera.domain.gastos.mesSiguiente
import com.example.appnevera.domain.gastos.resumenDe
import com.example.appnevera.domain.gastos.resumenRetiradasDe
import com.example.appnevera.domain.gastos.variacionRespecto
import com.example.appnevera.domain.gastos.subidasDePrecio
import com.example.appnevera.domain.model.Gasto
import com.example.appnevera.domain.model.LineaCompra
import com.example.appnevera.domain.model.Retirada
import com.example.appnevera.domain.ticket.ParserTicket
import kotlinx.datetime.LocalDate

/** Informe mensual: lo gastado en cada mes (suma de los totales de los tickets), con comparación y listado. */
@Composable
fun InformeScreen(
    gastos: List<Gasto>,
    hoy: LocalDate,
    onEliminar: (String) -> Unit,
    retiradas: List<Retirada>,
    presupuesto: Double?,
    lineasCompra: List<LineaCompra>,
    onGuardarPresupuesto: (Double?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Nevera.colores
    val mesHoy = hoy.month.ordinal + 1
    var anio by remember { mutableIntStateOf(hoy.year) }
    var mes by remember { mutableIntStateOf(mesHoy) }

    val actual = gastos.resumenDe(anio, mes)
    val (anioAnt, mesAnt) = mesAnterior(anio, mes)
    val anterior = gastos.resumenDe(anioAnt, mesAnt)
    val variacion = variacionRespecto(actual, anterior)
    val delMes = gastos
        .filter { it.fecha.year == anio && it.fecha.month.ordinal + 1 == mes }
        .sortedByDescending { it.fecha }
    val esMesActual = anio == hoy.year && mes == mesHoy
    val desperdicio = retiradas.resumenRetiradasDe(anio, mes)
    var editandoPresupuesto by remember { mutableStateOf(false) }
    var aQuitar by remember { mutableStateOf<Gasto?>(null) }

    aQuitar?.let { gasto ->
        AlertDialog(
            onDismissRequest = { aQuitar = null },
            title = { Text("¿Quitar esta compra?") },
            text = {
                Text(
                    "Se quita la compra del ${gasto.fecha.toString().takeLast(2).toInt()} por ${formatearEuros(gasto.total)} " +
                        "y sus productos dejan de contar en el informe. No se tocan los alimentos de la nevera.",
                )
            },
            confirmButton = {
                TextButton(onClick = { onEliminar(gasto.id); aQuitar = null }) { Text("Quitar") }
            },
            dismissButton = { TextButton(onClick = { aQuitar = null }) { Text("Cancelar") } },
        )
    }

    if (editandoPresupuesto) {
        DialogoPresupuesto(
            actual = presupuesto,
            onGuardar = { onGuardarPresupuesto(it); editandoPresupuesto = false },
            onCancelar = { editandoPresupuesto = false },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
                Text("Informe mensual", color = c.ink, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Flecha("‹", habilitada = true) {
                        val (a, m) = mesAnterior(anio, mes)
                        anio = a
                        mes = m
                    }
                    Text(
                        text = "${actual.nombreMes.replaceFirstChar { it.uppercase() }} $anio",
                        color = c.ink,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Flecha("›", habilitada = !esMesActual) {
                        val (a, m) = mesSiguiente(anio, mes)
                        anio = a
                        mes = m
                    }
                }

                Spacer(Modifier.height(16.dp))
                Column(Modifier.fillMaxWidth().tarjeta().padding(20.dp)) {
                    Text("GASTADO", color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = formatearEuros(actual.total),
                        color = c.ink,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "${actual.compras} ${if (actual.compras == 1) "compra" else "compras"}",
                        color = c.muted,
                        fontSize = 14.sp,
                    )
                    Text(
                        text = if (variacion != null) {
                            "$variacion respecto a ${anterior.nombreMes} (${formatearEuros(anterior.total)})"
                        } else {
                            "Sin gastos en ${anterior.nombreMes} para comparar"
                        },
                        color = c.muted,
                        fontSize = 14.sp,
                    )
                }

                Spacer(Modifier.height(16.dp))
                Column(Modifier.fillMaxWidth().tarjeta().padding(20.dp)) {
                    Text("PRESUPUESTO", color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                    Spacer(Modifier.height(8.dp))
                    if (presupuesto == null) {
                        Text("Sin presupuesto mensual. Fija uno y te aviso al acercarte.", color = c.muted, fontSize = 14.sp)
                    } else {
                        val estado = estadoPresupuesto(actual.total, presupuesto)
                        val color = when (estado) {
                            EstadoPresupuesto.DENTRO -> c.brand
                            EstadoPresupuesto.CERCA -> c.warn
                            EstadoPresupuesto.SUPERADO -> c.danger
                        }
                        LinearProgressIndicator(
                            progress = { (actual.total / presupuesto).coerceIn(0.0, 1.0).toFloat() },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                            color = color,
                            trackColor = c.soft,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${formatearEuros(actual.total)} de ${formatearEuros(presupuesto)}",
                            color = c.ink,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (estado == EstadoPresupuesto.SUPERADO) {
                                "Superado por ${formatearEuros(actual.total - presupuesto)}"
                            } else {
                                "Te quedan ${formatearEuros(presupuesto - actual.total)}"
                            },
                            color = if (estado == EstadoPresupuesto.SUPERADO) c.danger else c.muted,
                            fontSize = 14.sp,
                        )
                    }
                    Text(
                        text = if (presupuesto == null) "Fijar presupuesto" else "Cambiar presupuesto",
                        color = c.brand,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .clip(CircleShape)
                            .clickable { editandoPresupuesto = true }
                            .padding(vertical = 6.dp),
                    )
                }

                Spacer(Modifier.height(16.dp))
                Column(Modifier.fillMaxWidth().tarjeta().padding(20.dp)) {
                    Text("DESPERDICIO", color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                    Spacer(Modifier.height(8.dp))
                    val porcentaje = desperdicio.porcentajeTirado
                    if (porcentaje == null) {
                        Text(
                            "Sin datos este mes. Se apunta al pulsar Consumido o Tirar en el inventario.",
                            color = c.muted,
                            fontSize = 14.sp,
                        )
                    } else {
                        Text("$porcentaje % tirado", color = c.ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                        Text(
                            "${desperdicio.consumidas} consumidas · ${desperdicio.tiradas} tiradas",
                            color = c.muted,
                            fontSize = 14.sp,
                        )
                        val euros = retiradas.importeTiradoDe(anio, mes, lineasCompra)
                        if (euros != null && euros.importe > 0.0) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Tirado: ~${formatearEuros(euros.importe)}",
                                color = c.warn,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Estimado con los precios de tus tickets" +
                                    if (euros.sinPrecio > 0) " · ${euros.sinPrecio} de ${euros.totalTiradas} sin precio" else "",
                                color = c.muted,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }

                val porCategoria = gastoPorCategoria(lineasCompra, anio, mes)
                if (porCategoria.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Column(Modifier.fillMaxWidth().tarjeta().padding(20.dp)) {
                        Text("POR CATEGORÍA", color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                        porCategoria.take(6).forEach { g ->
                            Spacer(Modifier.height(12.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(g.nombre, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text(
                                    "${formatearEuros(g.importe)} · ${g.porcentaje} %",
                                    color = c.muted,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { g.porcentaje / 100f },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                color = c.brand,
                                trackColor = c.soft,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Según los productos de los tickets que guardaste con precio por línea.",
                            color = c.muted,
                            fontSize = 11.sp,
                        )
                    }
                }

                val subidas = subidasDePrecio(lineasCompra, hoy)
                if (subidas.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Column(Modifier.fillMaxWidth().tarjeta().padding(20.dp)) {
                        Text("PRECIOS QUE HAN SUBIDO", color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                        subidas.take(5).forEach { s ->
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(s.nombre, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${formatearEuros(s.anterior)} → ${formatearEuros(s.actual)} por unidad",
                                        color = c.muted,
                                        fontSize = 12.sp,
                                    )
                                }
                                Text("+${s.porcentaje} %", color = c.warn, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
                Text("Compras del mes", color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                if (delMes.isEmpty()) {
                    Text(
                        text = "Aún no hay compras este mes.\nAl añadir un ticket se guarda su total aquí.",
                        color = c.muted,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }

        items(delMes, key = { it.id }) { gasto ->
            Column(Modifier.padding(horizontal = 20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "${gasto.fecha.toString().takeLast(2).toInt()} de ${actual.nombreMes}",
                            color = c.ink,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Quitar",
                            color = c.danger,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .clip(CircleShape)
                                .clickable { aQuitar = gasto }
                                .padding(vertical = 4.dp),
                        )
                    }
                    Text(
                        text = formatearEuros(gasto.total),
                        color = c.ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                HorizontalDivider(color = c.line)
            }
        }
    }
}

@Composable
private fun Flecha(texto: String, habilitada: Boolean, onClick: () -> Unit) {
    val c = Nevera.colores
    Text(
        text = texto,
        color = if (habilitada) c.brand else c.line,
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(enabled = habilitada, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 2.dp),
    )
}

@Composable
internal fun DialogoPresupuesto(actual: Double?, onGuardar: (Double?) -> Unit, onCancelar: () -> Unit) {
    var texto by remember { mutableStateOf(actual?.let { formatearEuros(it).removeSuffix(" €") } ?: "") }
    val valor = ParserTicket.importeDeTexto(texto)?.takeIf { it > 0.0 }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Presupuesto mensual") },
        text = {
            OutlinedTextField(
                value = texto,
                onValueChange = { nuevo -> texto = nuevo.filter { it.isDigit() || it == ',' || it == '.' }.take(9) },
                label = { Text("Euros al mes") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        },
        confirmButton = {
            TextButton(onClick = { onGuardar(valor) }, enabled = valor != null) { Text("Guardar") }
        },
        dismissButton = {
            Row {
                if (actual != null) TextButton(onClick = { onGuardar(null) }) { Text("Quitar") }
                TextButton(onClick = onCancelar) { Text("Cancelar") }
            }
        },
    )
}
