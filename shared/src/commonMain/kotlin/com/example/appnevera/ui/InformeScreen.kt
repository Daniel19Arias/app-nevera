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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.appnevera.domain.gastos.formatearEuros
import com.example.appnevera.domain.gastos.mesAnterior
import com.example.appnevera.domain.gastos.mesSiguiente
import com.example.appnevera.domain.gastos.resumenDe
import com.example.appnevera.domain.gastos.variacionRespecto
import com.example.appnevera.domain.model.Gasto
import kotlinx.datetime.LocalDate

/** Informe mensual: lo gastado en cada mes (suma de los totales de los tickets), con comparación y listado. */
@Composable
fun InformeScreen(
    gastos: List<Gasto>,
    hoy: LocalDate,
    onEliminar: (String) -> Unit,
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
                                .clickable { onEliminar(gasto.id) }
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
