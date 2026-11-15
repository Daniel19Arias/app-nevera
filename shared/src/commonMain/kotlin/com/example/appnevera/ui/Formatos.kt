package com.example.appnevera.ui

import kotlinx.datetime.LocalDate

internal enum class Urgencia { PELIGRO, AVISO, OK }

/** Mañana o antes: peligro. Hasta 3 días: aviso. Resto: bien. */
internal fun urgencia(dias: Int): Urgencia = when {
    dias <= 1 -> Urgencia.PELIGRO
    dias <= 3 -> Urgencia.AVISO
    else -> Urgencia.OK
}

internal fun etiquetaDias(dias: Int): String = when {
    dias < 0 -> "Caducado"
    dias == 0 -> "Hoy"
    dias == 1 -> "Mañana"
    else -> "$dias días"
}

private val DIAS_CORTOS = listOf("lun", "mar", "mié", "jue", "vie", "sáb", "dom")
private val DIAS_LARGOS = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")
private val MESES_CORTOS = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")
private val MESES_LARGOS = listOf(
    "enero", "febrero", "marzo", "abril", "mayo", "junio", "julio",
    "agosto", "septiembre", "octubre", "noviembre", "diciembre",
)

/** "vie, 13 nov" */
internal fun fechaCorta(fecha: LocalDate): String =
    "${DIAS_CORTOS[fecha.dayOfWeek.ordinal]}, ${fecha.dayOfMonth} ${MESES_CORTOS[fecha.month.ordinal]}"

/** "Viernes 13 de noviembre" */
internal fun fechaLarga(fecha: LocalDate): String =
    "${DIAS_LARGOS[fecha.dayOfWeek.ordinal]} ${fecha.dayOfMonth} de ${MESES_LARGOS[fecha.month.ordinal]}"
