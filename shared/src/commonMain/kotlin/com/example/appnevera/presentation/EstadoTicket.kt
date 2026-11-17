package com.example.appnevera.presentation

import com.example.appnevera.domain.ticket.LineaTicket

/** Resultado de leer un ticket con la cámara, pendiente de que el usuario lo revise. */
sealed interface EstadoTicket {
    data object Ninguno : EstadoTicket
    data object Leyendo : EstadoTicket
    /** [filas] es el texto tal cual lo leyó el OCR (para revisar fallos de lectura). */
    data class Listo(
        val lineas: List<LineaTicket>,
        val total: String?,
        val filas: List<String> = emptyList(),
        /** Total del ticket como número (para guardarlo como gasto). */
        val totalImporte: Double? = null,
    ) : EstadoTicket
    data class Error(val mensaje: String, val filas: List<String> = emptyList()) : EstadoTicket
}
