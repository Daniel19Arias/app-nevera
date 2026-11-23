package com.example.appnevera.presentation

import com.example.appnevera.data.InventarioRepositoryEnMemoria
import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.LineaCompra
import com.example.appnevera.domain.repository.AlimentoRemoteDataSource
import com.example.appnevera.domain.repository.ProductoNoEncontradoException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate

/** Las líneas de un ticket quedan ligadas a su gasto y se van con él. */
@OptIn(ExperimentalCoroutinesApi::class)
class InventarioViewModelGastoLineasTest {

    private val hoy = LocalDate.parse("2026-11-23")

    private object RemotoVacio : AlimentoRemoteDataSource {
        override suspend fun obtenerProductoPorCodigo(codigo: String): Alimento =
            throw ProductoNoEncontradoException(codigo)
    }

    private fun alimento(nombre: String) = Alimento(
        id = nombre, nombre = nombre, codigoBarras = "", fechaCaducidad = LocalDate.parse("2026-12-01"), fechaRegistro = hoy,
    )

    private fun linea(nombre: String) = LineaCompra(hoy, nombre, 1, 2.0)

    @BeforeTest
    fun prepararMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun limpiarMain() = Dispatchers.resetMain()

    private fun vm() = InventarioViewModel(
        repositorio = InventarioRepositoryEnMemoria(),
        remoto = RemotoVacio,
        hoy = { hoy },
    ).also { it.uiState.value }

    @Test
    fun lasLineasDeUnTicketConTotalLlevanElIdDeSuGasto() = runTest {
        val vm = vm()

        vm.anadirAlimentos(listOf(alimento("Leche")), totalGastado = 10.0, lineas = listOf(linea("Leche")))

        val e = vm.uiState.first { it.lineasCompra.isNotEmpty() }
        assertEquals(e.gastos.single().id, e.lineasCompra.single().gastoId)
    }

    @Test
    fun alQuitarElGastoSeQuitanSusLineas() = runTest {
        val vm = vm()
        vm.anadirAlimentos(listOf(alimento("Leche")), totalGastado = 10.0, lineas = listOf(linea("Leche")))
        val id = vm.uiState.first { it.lineasCompra.isNotEmpty() }.gastos.single().id

        vm.eliminarGasto(id)

        val e = vm.uiState.first { it.gastos.isEmpty() }
        assertEquals(emptyList(), e.lineasCompra)
    }

    @Test
    fun sinTotalLasLineasNoTienenGastoYNoSeVenAfectadasPorQuitarOtro() = runTest {
        val vm = vm()
        vm.anadirAlimentos(listOf(alimento("Leche")), totalGastado = null, lineas = listOf(linea("Leche")))
        vm.anadirAlimentos(listOf(alimento("Pan")), totalGastado = 5.0, lineas = listOf(linea("Pan")))
        val estado = vm.uiState.first { it.lineasCompra.size == 2 }
        assertNull(estado.lineasCompra.first { it.nombre == "Leche" }.gastoId)

        vm.eliminarGasto(estado.gastos.single().id)

        assertEquals(listOf("Leche"), vm.uiState.first { it.gastos.isEmpty() }.lineasCompra.map { it.nombre })
    }
}
