package com.example.appnevera.domain.model

import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.todayIn

/** Días de margen por debajo de los cuales un alimento se considera "a punto de caducar". */
const val UMBRAL_PROXIMO_DIAS = 3

enum class NivelCaducidad { FRESCO, PROXIMO, CADUCADO }

/** Fecha de hoy en la zona horaria del dispositivo. */
@OptIn(ExperimentalTime::class)
fun fechaDeHoy(): LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault())

/** Días que faltan para caducar. Negativo si ya está caducado. */
fun Alimento.diasRestantes(hoy: LocalDate): Int = hoy.daysUntil(fechaCaducidad)

fun Alimento.nivelCaducidad(
    hoy: LocalDate,
    umbralDias: Int = UMBRAL_PROXIMO_DIAS,
): NivelCaducidad {
    val dias = diasRestantes(hoy)
    return when {
        dias < 0 -> NivelCaducidad.CADUCADO
        dias <= umbralDias -> NivelCaducidad.PROXIMO
        else -> NivelCaducidad.FRESCO
    }
}
