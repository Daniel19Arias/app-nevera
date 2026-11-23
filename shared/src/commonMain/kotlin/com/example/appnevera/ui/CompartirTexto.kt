package com.example.appnevera.ui

import androidx.compose.runtime.Composable

/** Devuelve una función que abre el menú de compartir del sistema con un [texto] (título, texto). */
@Composable
expect fun rememberCompartirTexto(): (titulo: String, texto: String) -> Unit
