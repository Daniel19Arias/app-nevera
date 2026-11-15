package com.example.appnevera.data

import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.NivelCaducidad
import com.example.appnevera.domain.model.nivelCaducidad
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

class InventarioRepositoryEnMemoriaTest {

    private fun alimento(id: String, caducidad: String) = Alimento(
        id = id,
        nombre = "Alimento $id",
        codigoBarras = "000$id",
        fechaCaducidad = LocalDate.parse(caducidad),
        fechaRegistro = LocalDate.parse("2026-11-13"),
    )

    @Test
    fun inventarioSeOrdenaPorCaducidad() = runTest {
        val repo = InventarioRepositoryEnMemoria()
        repo.anadir(alimento("1", "2026-12-20"))
        repo.anadir(alimento("2", "2026-11-15"))
        repo.anadir(alimento("3", "2026-12-01"))

        val ids = repo.observarInventario().first().map { it.id }
        assertEquals(listOf("2", "3", "1"), ids)
    }

    @Test
    fun eliminarQuitaElAlimento() = runTest {
        val repo = InventarioRepositoryEnMemoria()
        repo.anadir(alimento("1", "2026-12-20"))
        repo.eliminar("1")

        assertNull(repo.obtenerPorId("1"))
        assertEquals(emptyList(), repo.observarInventario().first())
    }

    @Test
    fun actualizarNoCreaAlimentosInexistentes() = runTest {
        val repo = InventarioRepositoryEnMemoria()
        repo.actualizar(alimento("9", "2026-12-20"))

        assertEquals(emptyList(), repo.observarInventario().first())
    }

    @Test
    fun nivelDeCaducidad() {
        val hoy = LocalDate.parse("2026-11-13")
        assertEquals(NivelCaducidad.CADUCADO, alimento("1", "2026-11-12").nivelCaducidad(hoy))
        assertEquals(NivelCaducidad.PROXIMO, alimento("2", "2026-11-15").nivelCaducidad(hoy))
        assertEquals(NivelCaducidad.FRESCO, alimento("3", "2026-12-01").nivelCaducidad(hoy))
    }
}
