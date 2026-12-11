package com.example.appnevera.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
actual fun <T : ViewModel> rememberViewModel(clave: String, crear: () -> T): T =
    viewModel(key = clave.ifEmpty { null }) { crear() }
