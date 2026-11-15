package com.example.appnevera.presentation

import com.example.appnevera.domain.model.Alimento

/** Resultado de escanear un código de barras, pendiente de que el usuario lo confirme. */
sealed interface Borrador {
    data object Ninguno : Borrador
    data object Buscando : Borrador
    data class Listo(val alimento: Alimento) : Borrador
    data class Error(val mensaje: String) : Borrador
}
