package com.example.appnevera.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView

@Composable
actual fun MantenerPantallaEncendida() {
    val vista = LocalView.current
    DisposableEffect(vista) {
        val antes = vista.keepScreenOn
        vista.keepScreenOn = true
        onDispose { vista.keepScreenOn = antes }
    }
}
