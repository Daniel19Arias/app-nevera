package com.example.appnevera.presentation

import com.example.appnevera.data.CompraRepositoryEnMemoria
import com.example.appnevera.data.InventarioRepositoryEnMemoria
import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.ItemCompra
import com.example.appnevera.domain.repository.AlimentoRemoteDataSource
import com.example.appnevera.domain.repository.CompraRepository
import com.example.appnevera.domain.repository.ProductoNoEncontradoException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate

/** "Reintentar" en el aviso de error de un guardado. */
@OptIn(ExperimentalCoroutinesApi::class)
class InventarioViewModelReintentarTest {

    private val hoy = LocalDate.parse("2026-11-23")

    private object RemotoVacio : AlimentoRemoteDataSource {
        override suspend fun obtenerProductoPorCodigo(codigo: String): Alimento =
            throw ProductoNoEncontradoException(codigo)
    }

    /** Lista de la compra que falla la primera vez que se le pide añadir, como una caída de red breve. */
    private class CompraQueFallaUnaVez : CompraRepository {
        private val base = CompraRepositoryEnMemoria()
        var intentos = 0
        override fun observar() = base.observar()
        override suspend fun refrescar() = base.refrescar()
        override suspend fun anadir(item: ItemCompra) {
            intentos++
            if (intentos == 1) throw IllegalStateException("sin red")
            base.anadir(item)
        }
        override suspend fun alternarMarcado(id: String) = base.alternarMarcado(id)
        override suspend fun actualizarCantidad(id: String, cantidad: Int) = base.actualizarCantidad(id, cantidad)
        override suspend fun eliminar(id: String) = base.eliminar(id)
    }

    @BeforeTest
    fun prepararMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun limpiarMain() = Dispatchers.resetMain()

    private fun vm(compras: CompraRepository) = InventarioViewModel(
        repositorio = InventarioRepositoryEnMemoria(),
        remoto = RemotoVacio,
        compras = compras,
        hoy = { hoy },
    ).also { it.uiState.value }

    @Test
    fun trasUnFalloSeOfreceReintentarYAlRepetirSeGuarda() = runTest {
        val compras = CompraQueFallaUnaVez()
        val vm = vm(compras)

        vm.anadirACompra("Sal")
        val fallo = vm.uiState.first { it.mensajeEsError }
        assertTrue(fallo.reintentarDisponible)
        assertTrue(fallo.compra.isEmpty())

        vm.reintentar()

        val ok = vm.uiState.first { it.compra.isNotEmpty() }
        assertEquals(listOf("Sal"), ok.compra.map { it.nombre })
        assertFalse(ok.reintentarDisponible)
        assertFalse(ok.mensajeEsError)
        assertEquals(2, compras.intentos)
    }

    @Test
    fun pasadoElAvisoYaNoSeOfreceReintentar() = runTest {
        val vm = vm(CompraQueFallaUnaVez())

        vm.anadirACompra("Sal")
        vm.uiState.first { it.mensajeEsError }
        vm.mensajeMostrado()

        assertFalse(vm.uiState.first { it.mensaje == null }.reintentarDisponible)
    }

    @Test
    fun sinFalloNoHayReintentar() = runTest {
        val vm = vm(CompraRepositoryEnMemoria())

        vm.anadirACompra("Sal")

        assertFalse(vm.uiState.first { it.compra.isNotEmpty() }.reintentarDisponible)
    }
}
