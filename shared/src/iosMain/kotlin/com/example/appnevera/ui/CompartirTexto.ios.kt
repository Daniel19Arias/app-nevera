package com.example.appnevera.ui

import androidx.compose.runtime.Composable
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication

@Composable
actual fun rememberCompartirTexto(): (titulo: String, texto: String) -> Unit = { _, texto ->
    val raiz = UIApplication.sharedApplication.keyWindow?.rootViewController
    val vista = UIActivityViewController(activityItems = listOf(texto), applicationActivities = null)
    raiz?.presentViewController(vista, animated = true, completion = null)
}
