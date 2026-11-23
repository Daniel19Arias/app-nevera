package com.example.appnevera.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.appnevera.domain.avisos.ConfigAvisos
import com.example.appnevera.domain.gastos.formatearEuros

/**
 * Ajustes de la app: nombre del hogar, tema, presupuesto mensual y cuenta.
 * El tema y el nombre se guardan solo en este móvil; el presupuesto va con la cuenta.
 */
@Composable
fun AjustesScreen(
    preferencias: Preferencias,
    presupuesto: Double?,
    onGuardarPresupuesto: (Double?) -> Unit,
    avisos: ConfigAvisos,
    onGuardarAvisos: (ConfigAvisos) -> Unit,
    onExportar: () -> Unit,
    email: String?,
    onCerrarSesion: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val c = Nevera.colores
    var editandoPresupuesto by remember { mutableStateOf(false) }
    var confirmandoSalida by remember { mutableStateOf(false) }
    var nombre by remember { mutableStateOf(preferencias.nombreHogar) }

    if (editandoPresupuesto) {
        DialogoPresupuesto(
            actual = presupuesto,
            onGuardar = { onGuardarPresupuesto(it); editandoPresupuesto = false },
            onCancelar = { editandoPresupuesto = false },
        )
    }
    if (confirmandoSalida && onCerrarSesion != null) {
        AlertDialog(
            onDismissRequest = { confirmandoSalida = false },
            title = { Text("¿Cerrar sesión?") },
            text = { Text("Tus datos siguen guardados en tu cuenta. Tendrás que volver a entrar para verlos.") },
            confirmButton = { TextButton(onClick = { confirmandoSalida = false; onCerrarSesion() }) { Text("Cerrar sesión") } },
            dismissButton = { TextButton(onClick = { confirmandoSalida = false }) { Text("Cancelar") } },
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .padding(bottom = paddingInferiorLista()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Ajustes", color = c.ink, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)

        Seccion("Hogar") {
            OutlinedTextField(
                value = nombre,
                onValueChange = { nombre = it.take(30); preferencias.cambiarNombreHogar(nombre) },
                label = { Text("Nombre (sale en el saludo)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Seccion("Apariencia") {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ModoTema.entries.forEach { modo ->
                    Chip(modo.etiqueta, seleccionado = preferencias.modoTema == modo) { preferencias.cambiarTema(modo) }
                }
            }
            Text("Solo afecta a este móvil.", color = c.muted, fontSize = 12.sp)
        }

        Seccion("Presupuesto mensual") {
            Text(
                text = presupuesto?.let { formatearEuros(it) } ?: "Sin presupuesto",
                color = c.ink,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            BotonSecundario(if (presupuesto == null) "Fijar presupuesto" else "Cambiar presupuesto", { editandoPresupuesto = true })
        }

        Seccion("Avisos de caducidad") {
            Text(avisos.resumen(), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ConfigAvisos.NOMBRES_DIAS.forEachIndexed { i, nombreDia ->
                    val dia = i + 1
                    Chip(nombreDia, seleccionado = dia in avisos.dias) {
                        onGuardarAvisos(avisos.copy(dias = if (dia in avisos.dias) avisos.dias - dia else avisos.dias + dia))
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotonSecundario("−", { onGuardarAvisos(avisos.copy(hora = (avisos.hora + 23) % 24)) })
                Text("${avisos.hora.toString().padStart(2, '0')}:00", color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                BotonSecundario("+", { onGuardarAvisos(avisos.copy(hora = (avisos.hora + 1) % 24)) })
            }
            Text("Hora de España. Se avisa de lo que caduca en los próximos días.", color = c.muted, fontSize = 12.sp)
        }

        Seccion("Mis datos") {
            Text(
                "Descarga todo lo tuyo (nevera, lista, gastos, retiradas y ajustes) en un archivo de texto para guardarlo donde quieras.",
                color = c.muted,
                fontSize = 13.sp,
            )
            BotonSecundario("Exportar mis datos", onExportar)
        }

        if (onCerrarSesion != null) {
            Seccion("Cuenta") {
                if (!email.isNullOrBlank()) Text(email, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                BotonSecundario("Cerrar sesión", { confirmandoSalida = true })
            }
        }

        Seccion("Acerca de") {
            Text(
                "Frescor: tu nevera, tu compra y tu gasto en un solo sitio. Los datos se guardan en tu cuenta.",
                color = c.muted,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun Seccion(titulo: String, contenido: @Composable () -> Unit) {
    val c = Nevera.colores
    Column(Modifier.fillMaxWidth().tarjeta().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(titulo.uppercase(), color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
        contenido()
    }
}
