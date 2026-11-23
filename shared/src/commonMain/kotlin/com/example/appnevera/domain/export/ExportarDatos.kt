package com.example.appnevera.domain.export

import com.example.appnevera.presentation.InventarioUiState
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private const val VERSION_EXPORTACION = 1

private val jsonBonito = Json { prettyPrint = true }

/**
 * Todos los datos del usuario en un JSON legible, para guardarlos o llevárselos a otra parte
 * (copia propia, además de la que ya hay en la cuenta).
 */
fun exportarDatosJson(estado: InventarioUiState): String {
    val raiz = buildJsonObject {
        put("version", VERSION_EXPORTACION)
        put("exportado", estado.hoy.toString())
        put("alimentos", buildJsonArray {
            estado.alimentos.forEach { a ->
                add(buildJsonObject {
                    put("nombre", a.nombre)
                    put("codigoBarras", a.codigoBarras)
                    put("categoria", a.categoria.name)
                    put("ubicacion", a.ubicacion.name)
                    put("caducidad", a.fechaCaducidad.toString())
                    put("registrado", a.fechaRegistro.toString())
                    put("cantidad", a.cantidad)
                    put("sinGluten", a.sinGluten)
                })
            }
        })
        put("listaCompra", buildJsonArray {
            estado.compra.forEach { i ->
                add(buildJsonObject {
                    put("nombre", i.nombre)
                    put("nota", i.nota)
                    put("cantidad", i.cantidad)
                    put("marcado", i.marcado)
                })
            }
        })
        put("gastos", buildJsonArray {
            estado.gastos.forEach { g ->
                add(buildJsonObject {
                    put("fecha", g.fecha.toString())
                    put("total", g.total)
                })
            }
        })
        put("lineasCompra", buildJsonArray {
            estado.lineasCompra.forEach { l ->
                add(buildJsonObject {
                    put("fecha", l.fecha.toString())
                    put("nombre", l.nombre)
                    put("unidades", l.unidades)
                    put("importe", l.importe)
                })
            }
        })
        put("retiradas", buildJsonArray {
            estado.retiradas.forEach { r ->
                add(buildJsonObject {
                    put("fecha", r.fecha.toString())
                    put("nombre", r.nombre)
                    put("categoria", r.categoria.name)
                    put("unidades", r.unidades)
                    put("motivo", if (r.consumida) "consumido" else "tirado")
                })
            }
        })
        put("presupuestoMensual", estado.presupuesto?.let { JsonPrimitive(it) } ?: JsonNull)
        put("basicos", JsonArray(estado.basicos.map { JsonPrimitive(it) }))
        put("recetasFavoritas", JsonArray(estado.recetasFavoritas.map { JsonPrimitive(it) }))
    }
    return jsonBonito.encodeToString(JsonObject.serializer(), raiz)
}
