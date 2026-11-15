package com.example.appnevera.presentation

import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.ItemCompra
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/**
 * Datos de demostración del prototipo. Sirven para ver la app con contenido
 * mientras no haya base de datos configurada.
 */

private class Demo(val nombre: String, val categoria: Categoria, val cantidad: String, val dias: Int)

private fun List<Demo>.aAlimentos(hoy: LocalDate, prefijoId: String): List<Alimento> =
    mapIndexed { i, d ->
        Alimento(
            id = "$prefijoId-${i + 1}",
            nombre = d.nombre,
            codigoBarras = "",
            categoria = d.categoria,
            fechaCaducidad = hoy.plus(DatePeriod(days = d.dias)),
            fechaRegistro = hoy,
            cantidad = d.cantidad,
        )
    }

fun alimentosDemo(hoy: LocalDate): List<Alimento> = listOf(
    Demo("Leche entera 1 L", Categoria.LACTEOS, "2 uds", 3),
    Demo("Yogur natural ×4", Categoria.LACTEOS, "4 uds", 6),
    Demo("Queso fresco 250 g", Categoria.LACTEOS, "1 ud", 1),
    Demo("Mantequilla 250 g", Categoria.LACTEOS, "1 ud", 30),
    Demo("Espinacas baby 200 g", Categoria.VERDURA, "1 bolsa", 0),
    Demo("Tomates en rama", Categoria.VERDURA, "6 uds", 5),
    Demo("Zanahorias 1 kg", Categoria.VERDURA, "1 bolsa", 12),
    Demo("Pimientos rojos", Categoria.VERDURA, "3 uds", 4),
    Demo("Fresas 500 g", Categoria.FRUTA, "1 bandeja", 2),
    Demo("Manzanas Fuji", Categoria.FRUTA, "5 uds", 9),
    Demo("Pechuga de pollo 600 g", Categoria.CARNE, "1 bandeja", 1),
    Demo("Jamón cocido 150 g", Categoria.CARNE, "1 sobre", 5),
    Demo("Salchichas frescas", Categoria.CARNE, "6 uds", -1),
    Demo("Salmón fresco", Categoria.PESCADO, "2 filetes", 1),
    Demo("Hummus 250 g", Categoria.OTROS, "1 ud", 8),
    Demo("Zumo de naranja 1 L", Categoria.OTROS, "1 ud", 15),
).aAlimentos(hoy, "demo")

fun compraDemo(): List<ItemCompra> = listOf(
    ItemCompra("compra-1", "Huevos camperos", "Se acabaron ayer"),
    ItemCompra("compra-2", "Pan de molde", "Quedan 0"),
    ItemCompra("compra-3", "Aceite de oliva 1 L", "Se acabó hace 3 días"),
)
