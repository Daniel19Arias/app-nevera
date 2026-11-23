package com.example.appnevera.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

@Composable
actual fun ManejarAtras(activo: Boolean, onAtras: () -> Unit) {
    BackHandler(enabled = activo, onBack = onAtras)
}
