package com.example.appnevera.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.DatosAlimento
import com.example.appnevera.domain.model.limpiarNombre

/** Formulario de nombre, unidades y categoría, para editar un alimento o darlo de alta a mano. */
@Composable
internal fun DialogoAlimento(
    titulo: String,
    textoGuardar: String,
    inicial: DatosAlimento,
    onGuardar: (DatosAlimento) -> Unit,
    onCancelar: () -> Unit,
    /** Propone categoría a partir del nombre que se va escribiendo (mientras el usuario no elija una). */
    sugerirCategoria: ((String) -> Categoria?)? = null,
) {
    val c = Nevera.colores
    var categoriaElegida by remember { mutableStateOf(false) }
    var nombre by remember { mutableStateOf(inicial.nombre) }
    var unidades by remember { mutableIntStateOf(inicial.unidades) }
    var categoria by remember { mutableStateOf(inicial.categoria) }
    val valido = limpiarNombre(nombre).isNotEmpty()

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(titulo) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = {
                        nombre = it.take(60)
                        if (!categoriaElegida) sugerirCategoria?.invoke(nombre)?.let { sugerida -> categoria = sugerida }
                    },
                    label = { Text("Nombre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Unidades", color = c.muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Stepper(unidades, { unidades = it })
                }
                Text("Categoría", color = c.muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Categoria.entries.forEach { cat ->
                        Chip(cat.etiqueta, seleccionado = categoria == cat) {
                            categoria = cat
                            categoriaElegida = true
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onGuardar(DatosAlimento(limpiarNombre(nombre), unidades, categoria)) },
                enabled = valido,
            ) { Text(textoGuardar) }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } },
    )
}
