package com.example.appnevera.domain

import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.diasRestantes
import kotlinx.datetime.LocalDate

private const val MAX_LINEAS = 4
private const val DIAS_AVISO = 3

/** Texto corto con lo que caduca en [DIAS_AVISO] días o antes (para el widget), o un mensaje tranquilizador. */
fun resumenCaducidad(alimentos: List<Alimento>, hoy: LocalDate): String {
    val proximos = alimentos.filter { it.diasRestantes(hoy) <= DIAS_AVISO }.sortedBy { it.fechaCaducidad }
    if (proximos.isEmpty()) return "Nada caduca en los próximos $DIAS_AVISO días"
    val lineas = proximos.take(MAX_LINEAS).joinToString("\n") { a ->
        val d = a.diasRestantes(hoy)
        "• ${a.nombre}: " + when {
            d < 0 -> "caducado"
            d == 0 -> "hoy"
            d == 1 -> "mañana"
            else -> "en $d días"
        }
    }
    val resto = proximos.size - MAX_LINEAS
    return if (resto > 0) "$lineas\n+ $resto más" else lineas
}
