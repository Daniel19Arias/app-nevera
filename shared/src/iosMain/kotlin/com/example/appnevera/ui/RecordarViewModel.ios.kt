package com.example.appnevera.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel

@Composable
actual fun <T : ViewModel> rememberViewModel(clave: String, crear: () -> T): T =
    remember(clave) { crear() }
