package com.example.appnevera.presentation

import com.example.appnevera.domain.compra.Sugerencia
import com.example.appnevera.domain.compra.sugerenciasDeCompra
import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.Gasto
import com.example.appnevera.domain.model.LineaCompra
import com.example.appnevera.domain.model.Retirada
import com.example.appnevera.domain.model.ItemCompra
import com.example.appnevera.domain.model.UMBRAL_PROXIMO_DIAS
import com.example.appnevera.domain.model.diasRestantes
import kotlinx.datetime.LocalDate

data class InventarioUiState(
    /** Todos los alimentos, ordenados por fecha de caducidad más próxima. */
    val alimentos: List<Alimento> = emptyList(),
    val compra: List<ItemCompra> = emptyList(),
    /** Total de cada ticket guardado, para el informe mensual. */
    val gastos: List<Gasto> = emptyList(),
    /** Líneas de todos los tickets guardados, para el historial de precios. */
    val lineasCompra: List<LineaCompra> = emptyList(),
    /** Lo consumido y lo tirado, para medir el desperdicio. */
    val retiradas: List<Retirada> = emptyList(),
    /** Presupuesto mensual de compra en euros, o null si no hay. */
    val presupuesto: Double? = null,
    /** Productos que siempre deben haber en casa. */
    val basicos: List<String> = emptyList(),
    /** Nombres de las recetas marcadas como favoritas. */
    val recetasFavoritas: List<String> = emptyList(),
    val borrador: Borrador = Borrador.Ninguno,
    val ticket: EstadoTicket = EstadoTicket.Ninguno,
    val cargando: Boolean = false,
    /** Mensaje puntual para mostrar al usuario (éxito o error). */
    val mensaje: String? = null,
    /** El mensaje es un fallo (no se guardó o no se pudo cargar), no una confirmación. */
    val mensajeEsError: Boolean = false,
    /** Se acaba de consumir o tirar algo y todavía se puede deshacer. */
    val deshacerDisponible: Boolean = false,
    /** El último fallo se puede repetir con un botón "Reintentar". */
    val reintentarDisponible: Boolean = false,
    val hoy: LocalDate,
) {
    /** Alimentos caducados o que caducan en los próximos [UMBRAL_PROXIMO_DIAS] días. */
    val proximosACaducar: List<Alimento>
        get() = alimentos.filter { it.diasRestantes(hoy) <= UMBRAL_PROXIMO_DIAS }

    /** Productos que consumes a menudo y no tienes, para añadirlos a la compra de un toque. */
    val sugerencias: List<Sugerencia>
        get() = sugerenciasDeCompra(retiradas, alimentos, compra, hoy, basicos)
}
