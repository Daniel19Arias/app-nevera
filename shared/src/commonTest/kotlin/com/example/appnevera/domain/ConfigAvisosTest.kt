package com.example.appnevera.domain

import com.example.appnevera.data.AjustesRepositoryEnMemoria
import com.example.appnevera.domain.avisos.ConfigAvisos
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConfigAvisosTest {
    @Test fun porDefectoTodosLosDiasALas8() {
        val c = ConfigAvisos()
        assertEquals("Todos los días a las 08:00", c.resumen())
        assertTrue(c.activos)
    }

    @Test fun sinDiasEstaDesactivado() {
        val c = ConfigAvisos(9, emptySet())
        assertFalse(c.activos)
        assertEquals("Avisos desactivados", c.resumen())
    }

    @Test fun resumenConAlgunosDias() {
        assertEquals("Lun, Mié a las 20:00", ConfigAvisos(20, setOf(3, 1)).resumen())
    }

    @Test fun normalizaHoraYDias() {
        val c = ConfigAvisos(30, setOf(0, 2, 9)).normalizada()
        assertEquals(23, c.hora)
        assertEquals(setOf(2), c.dias)
    }

    @Test fun elRepositorioGuardaNormalizado() = runTest {
        val repo = AjustesRepositoryEnMemoria()
        repo.guardarAvisos(ConfigAvisos(-4, setOf(5, 8)))
        assertEquals(ConfigAvisos(0, setOf(5)), repo.observarAvisos().value)
    }
}
