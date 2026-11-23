package com.example.appnevera.ui

import androidx.compose.runtime.Composable

/** Mientras [activo], el botón Atrás del sistema llama a [onAtras] en vez de cerrar la app. */
@Composable
expect fun ManejarAtras(activo: Boolean, onAtras: () -> Unit)
