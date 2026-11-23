package com.example.appnevera.presentation

import com.example.appnevera.data.CompraRepositoryEnMemoria
import com.example.appnevera.data.InventarioRepositoryEnMemoria
import com.example.appnevera.data.RetiradaRepositoryEnMemoria
import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.ItemCompra
import com.example.appnevera.domain.repository.AlimentoRemoteDataSource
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

/** Deshacer el último Consumido o Tirar. */
@OptIn(ExperimentalCoroutinesApi::class)
class InventarioViewModelDeshacerTest {

    private val hoy = LocalDate.parse("2026-11-23")

    private object RemotoVacio : AlimentoRemoteDataSource {
        override suspend fun obtenerProductoPorCodigo(codigo: String): Alimento =
            throw ProductoNoEncontradoException(codigo)
    }

    private fun alimento(nombre: String, cantidad: String = "1 ud") = Alimento(
        id = nombre,
        nombre = nombre,
        codigoBarras = "",
        fechaCaducidad = LocalDate.parse("2026-11-30"),
        fechaRegistro = hoy,
        cantidad = cantidad,
    )

    @BeforeTest
    fun prepararMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun limpiarMain() = Dispatchers.resetMain()

    private fun vm(
        alimentos: List<Alimento>,
        retiradas: RetiradaRepositoryEnMemoria = RetiradaRepositoryEnMemoria(),
        compras: CompraRepositoryEnMemoria = CompraRepositoryEnMemoria(),
    ) = InventarioViewModel(
        repositorio = InventarioRepositoryEnMemoria(alimentos),
        remoto = RemotoVacio,
        compras = compras,
        retiradas = retiradas,
        hoy = { hoy },
    ).also { it.uiState.value }

    @Test
    fun consumirEnteroYDeshacerDejaTodoComoAntes() = runTest {
        val vm = vm(listOf(alimento("Leche")))

        vm.consumir("Leche", reponer = true)
        val tras = vm.uiState.first { it.alimentos.isEmpty() }
        assertTrue(tras.deshacerDisponible)
        assertEquals(1, tras.compra.size)
        assertEquals(1, tras.retiradas.size)

        vm.deshacer()

        val despues = vm.uiState.first { it.alimentos.isNotEmpty() }
        assertEquals(alimento("Leche"), despues.alimentos.single())
        assertTrue(despues.compra.isEmpty())
        assertTrue(despues.retiradas.isEmpty())
        assertFalse(despues.deshacerDisponible)
    }

    @Test
    fun consumoParcialSeDeshaceRecuperandoLasUnidades() = runTest {
        val vm = vm(listOf(alimento("Yogures", "4 uds")))

        vm.consumir("Yogures", reponer = true, unidades = 2)
        assertEquals("2 uds", vm.uiState.first { it.alimentos.single().cantidad == "2 uds" }.alimentos.single().cantidad)

        vm.deshacer()

        val a = vm.uiState.first { it.alimentos.single().cantidad == "4 uds" }
        assertTrue(a.retiradas.isEmpty())
    }

    @Test
    fun noQuitaDeLaCompraLoQueYaEstabaAntesDeConsumir() = runTest {
        val vm = vm(
            listOf(alimento("Leche")),
            compras = CompraRepositoryEnMemoria(listOf(ItemCompra("c1", "leche", ""))),
        )

        vm.consumir("Leche", reponer = true)
        vm.deshacer()

        assertEquals(listOf("leche"), vm.uiState.first { it.alimentos.isNotEmpty() }.compra.map { it.nombre })
    }

    @Test
    fun tirarTambienSeDeshace() = runTest {
        val vm = vm(listOf(alimento("Pollo")))

        vm.consumir("Pollo", reponer = false)
        vm.uiState.first { it.alimentos.isEmpty() }
        vm.deshacer()

        val e = vm.uiState.first { it.alimentos.isNotEmpty() }
        assertTrue(e.retiradas.isEmpty())
        assertTrue(e.compra.isEmpty())
    }

    @Test
    fun soloSeDeshaceLoUltimo() = runTest {
        val vm = vm(listOf(alimento("A"), alimento("B")))

        vm.consumir("A", reponer = false)
        vm.consumir("B", reponer = false)
        vm.uiState.first { it.alimentos.isEmpty() }
        vm.deshacer()

        val e = vm.uiState.first { it.alimentos.isNotEmpty() }
        assertEquals(listOf("B"), e.alimentos.map { it.nombre })
        assertEquals(listOf("A"), e.retiradas.map { it.nombre })
        assertFalse(e.deshacerDisponible)
    }

    @Test
    fun cualquierOtraEscrituraInvalidaElDeshacer() = runTest {
        val vm = vm(listOf(alimento("Leche")))

        vm.consumir("Leche", reponer = false)
        vm.anadirACompra("Sal")

        assertFalse(vm.uiState.first { it.compra.isNotEmpty() }.deshacerDisponible)
    }

    @Test
    fun pasadoElAvisoYaNoSeOfreceDeshacer() = runTest {
        val vm = vm(listOf(alimento("Leche")))

        vm.consumir("Leche", reponer = false)
        vm.mensajeMostrado()

        assertFalse(vm.uiState.first { it.alimentos.isEmpty() }.deshacerDisponible)
    }
}
