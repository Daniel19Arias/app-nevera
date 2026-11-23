package com.example.appnevera.domain

import com.example.appnevera.domain.export.exportarDatosJson
import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.Gasto
import com.example.appnevera.presentation.InventarioUiState
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExportarDatosTest {
    private val hoy = LocalDate.parse("2026-11-23")

    @Test fun exportaTodoYEsJsonValido() {
        val estado = InventarioUiState(
            alimentos = listOf(
                Alimento("1", "Leche \"entera\"", "123", fechaCaducidad = LocalDate.parse("2026-12-01"), fechaRegistro = hoy),
            ),
            gastos = listOf(Gasto("g", hoy, 12.5)),
            presupuesto = 300.0,
            basicos = listOf("Leche"),
            hoy = hoy,
        )
        val json = Json.parseToJsonElement(exportarDatosJson(estado)).jsonObject
        assertEquals("2026-11-23", json["exportado"]!!.jsonPrimitive.content)
        val a = json["alimentos"]!!.jsonArray.single().jsonObject
        assertEquals("Leche \"entera\"", a["nombre"]!!.jsonPrimitive.content)
        assertEquals("2026-12-01", a["caducidad"]!!.jsonPrimitive.content)
        assertEquals("12.5", json["gastos"]!!.jsonArray.single().jsonObject["total"]!!.jsonPrimitive.content)
        assertEquals("300.0", json["presupuestoMensual"]!!.jsonPrimitive.content)
        assertEquals(1, json["basicos"]!!.jsonArray.size)
    }

    @Test fun sinDatosSigueSiendoValido() {
        val json = Json.parseToJsonElement(exportarDatosJson(InventarioUiState(hoy = hoy))).jsonObject
        assertTrue(json["alimentos"]!!.jsonArray.isEmpty())
        assertEquals("null", json["presupuestoMensual"]!!.toString())
    }
}
