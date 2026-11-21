package com.example.appnevera.domain.gastos

enum class EstadoPresupuesto { DENTRO, CERCA, SUPERADO }

/** Fracción del presupuesto a partir de la cual se avisa de que queda poco. */
const val UMBRAL_CERCA_PRESUPUESTO = 0.8

/**
 * DENTRO: queda más del 20 %. CERCA: se ha gastado el 80 % o más, sin pasarse.
 * SUPERADO: se ha gastado más que el presupuesto.
 */
fun estadoPresupuesto(gastado: Double, presupuesto: Double): EstadoPresupuesto = when {
    gastado > presupuesto -> EstadoPresupuesto.SUPERADO
    gastado >= presupuesto * UMBRAL_CERCA_PRESUPUESTO -> EstadoPresupuesto.CERCA
    else -> EstadoPresupuesto.DENTRO
}
