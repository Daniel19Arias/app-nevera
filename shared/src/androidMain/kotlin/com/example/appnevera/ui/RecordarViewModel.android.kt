package com.example.appnevera.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.cancel

/** Guarda el ViewModel pedido dentro de uno propio, porque `viewModel()` exige un tipo concreto (reified). */
private class Contenedor<T : ViewModel>(val valor: T) : ViewModel() {
    override fun onCleared() {
        valor.viewModelScope.cancel()
    }
}

@Composable
actual fun <T : ViewModel> rememberViewModel(clave: String, crear: () -> T): T =
    viewModel<Contenedor<T>>(key = clave.ifEmpty { null }) { Contenedor(crear()) }.valor
