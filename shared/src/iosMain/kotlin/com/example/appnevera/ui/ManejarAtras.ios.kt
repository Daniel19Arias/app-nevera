package com.example.appnevera.ui

import androidx.compose.runtime.Composable

// iOS no tiene botón Atrás del sistema: nada que interceptar.
@Composable
actual fun ManejarAtras(activo: Boolean, onAtras: () -> Unit) = Unit
