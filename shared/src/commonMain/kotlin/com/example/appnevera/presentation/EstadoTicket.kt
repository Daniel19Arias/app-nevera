package com.example.appnevera.presentation

import com.example.appnevera.domain.ticket.LineaTicket

/** Resultado de leer un ticket con la cámara, pendiente de que el usuario lo revise. */
sealed interface EstadoTicket {
    data object Ninguno : EstadoTicket
    data object Leyendo : EstadoTicket
    data class Listo(val lineas: List<LineaTicket>, val total: String?) : EstadoTicket
    data class Error(val mensaje: String) : EstadoTicket
}
