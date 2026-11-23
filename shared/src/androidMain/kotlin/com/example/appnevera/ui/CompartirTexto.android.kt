package com.example.appnevera.ui

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
actual fun rememberCompartirTexto(): (titulo: String, texto: String) -> Unit {
    val contexto: Context = LocalContext.current
    return remember(contexto) {
        { titulo, texto ->
            runCatching {
                val envio = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, titulo)
                    putExtra(Intent.EXTRA_TEXT, texto)
                }
                contexto.startActivity(Intent.createChooser(envio, titulo).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
}
