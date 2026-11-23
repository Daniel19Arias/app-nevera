package com.example.appnevera.domain.avisos

/**
 * Cuándo quiere recibir los avisos de caducidad: [hora] (0–23, hora de España) y [dias]
 * (1 = lunes … 7 = domingo). Sin días no se avisa nunca.
 */
data class ConfigAvisos(val hora: Int = 8, val dias: Set<Int> = TODOS_LOS_DIAS) {
    val activos: Boolean get() = dias.isNotEmpty()

    /** Valores válidos: hora dentro de 0–23 y solo días 1–7. */
    fun normalizada() = ConfigAvisos(hora.coerceIn(0, 23), dias.filter { it in 1..7 }.toSet())

    /** Texto para mostrar, p. ej. "Todos los días a las 08:00" o "Lun, mié a las 20:00". */
    fun resumen(): String {
        val h = "${hora.toString().padStart(2, '0')}:00"
        return when {
            dias.isEmpty() -> "Avisos desactivados"
            dias.size == 7 -> "Todos los días a las $h"
            else -> dias.sorted().joinToString(", ") { NOMBRES_DIAS[it - 1] } + " a las $h"
        }
    }

    companion object {
        val TODOS_LOS_DIAS: Set<Int> = (1..7).toSet()
        val NOMBRES_DIAS = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
    }
}
