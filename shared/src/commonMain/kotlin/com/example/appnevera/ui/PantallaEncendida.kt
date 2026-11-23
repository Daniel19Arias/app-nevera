package com.example.appnevera.ui

import androidx.compose.runtime.Composable

/** Mientras esté en la composición, el sistema no apaga la pantalla (p. ej. en la lista de la compra). */
@Composable
expect fun MantenerPantallaEncendida()
