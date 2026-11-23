package com.example.appnevera.presentation

import com.example.appnevera.data.CompraRepositoryEnMemoria
import com.example.appnevera.data.InventarioRepositoryEnMemoria
import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.ItemCompra
import com.example.appnevera.domain.repository.AlimentoRemoteDataSource
import com.example.appnevera.domain.repository.ProductoNoEncontradoException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate

/** Al terminar la compra, lo cogido pasa (o no) a la nevera y sale de la lista. */
@OptIn(ExperimentalCoroutinesApi::class)
class InventarioViewModelTerminarCompraTest {

    private val hoy = LocalDate.parse("2026-11-23")

    private object RemotoVacio : AlimentoRemoteDataSource {
        override suspend fun obtenerProductoPorCodigo(codigo: String): Alimento =
            throw ProductoNoEncontradoException(codigo)
    }

    @BeforeTest
    fun prepararMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun limpiarMain() = Dispatchers.resetMain()

    private fun vm(items: List<ItemCompra>) = InventarioViewModel(
        repositorio = InventarioRepositoryEnMemoria(),
        remoto = RemotoVacio,
        compras = CompraRepositoryEnMemoria(items),
        hoy = { hoy },
    ).also { it.uiState.value }

    @Test
    fun loElegidoPasaALaNeveraYTodoLoCogidoSaleDeLaLista() = runTest {
        val vm = vm(
            listOf(
                ItemCompra("1", "Leche", "", marcado = true),
                ItemCompra("2", "Papel de cocina", "", marcado = true),
                ItemCompra("3", "Huevos", "", marcado = false),
            ),
        )

        vm.terminarCompra(aNevera = setOf("1"))

        val e = vm.uiState.first { it.alimentos.isNotEmpty() }
        assertEquals(listOf("Leche"), e.alimentos.map { it.nombre })
        assertEquals(listOf("Huevos"), e.compra.map { it.nombre })
    }

    @Test
    fun sinNadaElegidoSoloSeQuitaDeLaLista() = runTest {
        val vm = vm(listOf(ItemCompra("1", "Leche", "", marcado = true)))

        vm.terminarCompra(aNevera = emptySet())

        val e = vm.uiState.first { it.compra.isEmpty() }
        assertTrue(e.alimentos.isEmpty())
    }

    @Test
    fun sinNadaMarcadoNoHaceNada() = runTest {
        val vm = vm(listOf(ItemCompra("1", "Leche", "", marcado = false)))

        vm.terminarCompra(aNevera = setOf("1"))

        val e = vm.uiState.first { it.compra.isNotEmpty() }
        assertTrue(e.alimentos.isEmpty())
        assertEquals(1, e.compra.size)
    }

    @Test
    fun cambiarLaCantidadDeUnArticuloSeAcotaDe1A99() = runTest {
        val vm = vm(listOf(ItemCompra("1", "Leche", "")))

        vm.cambiarCantidadCompra("1", 6)
        assertEquals(6, vm.uiState.first { it.compra.single().cantidad == 6 }.compra.single().cantidad)

        vm.cambiarCantidadCompra("1", 0)
        assertEquals(1, vm.uiState.first { it.compra.single().cantidad == 1 }.compra.single().cantidad)

        vm.cambiarCantidadCompra("1", 500)
        assertEquals(99, vm.uiState.first { it.compra.single().cantidad == 99 }.compra.single().cantidad)
    }

    @Test
    fun alPasarANeveraSeConservanLasUnidadesCompradas() = runTest {
        val vm = vm(listOf(ItemCompra("1", "Yogur", "", marcado = true, cantidad = 4)))

        vm.terminarCompra(aNevera = setOf("1"))

        assertEquals("4 uds", vm.uiState.first { it.alimentos.isNotEmpty() }.alimentos.single().cantidad)
    }

    @Test
    fun alternarBasicoLoMarcaYLoDesmarca() = runTest {
        val vm = vm(emptyList())

        vm.alternarBasico("  Leche ")
        assertEquals(listOf("Leche"), vm.uiState.first { it.basicos.isNotEmpty() }.basicos)

        vm.alternarBasico("LECHE")
        assertTrue(vm.uiState.first { it.basicos.isEmpty() }.basicos.isEmpty())
    }

    @Test
    fun unBasicoQueFaltaSaleEnLasSugerenciasYAlAnadirloLlevaSuNota() = runTest {
        val vm = vm(emptyList())
        vm.alternarBasico("Huevos")
        assertEquals(listOf("Huevos"), vm.uiState.first { it.sugerencias.isNotEmpty() }.sugerencias.map { it.nombre })

        vm.anadirSugerencia("Huevos")

        val e = vm.uiState.first { it.compra.isNotEmpty() }
        assertEquals("Básico de casa", e.compra.single().nota)
        assertTrue(e.sugerencias.isEmpty())
    }

    @Test
    fun alternarRecetaFavoritaLaMarcaYLaDesmarca() = runTest {
        val vm = vm(emptyList())

        vm.alternarRecetaFavorita("Tortilla de patatas")
        assertEquals(listOf("Tortilla de patatas"), vm.uiState.first { it.recetasFavoritas.isNotEmpty() }.recetasFavoritas)

        vm.alternarRecetaFavorita("Tortilla de patatas")
        assertTrue(vm.uiState.first { it.recetasFavoritas.isEmpty() }.recetasFavoritas.isEmpty())
    }

    @Test
    fun cocinarGastaUnaUnidadDeCadaAlimentoYAnotaElConsumo() = runTest {
        val repositorio = InventarioRepositoryEnMemoria(
            listOf(
                Alimento("h", "Huevos", "", cantidad = "6 uds", fechaCaducidad = LocalDate.parse("2026-12-01"), fechaRegistro = hoy),
                Alimento("p", "Patatas", "", cantidad = "1 ud", fechaCaducidad = LocalDate.parse("2026-12-01"), fechaRegistro = hoy),
            ),
        )
        val vm = InventarioViewModel(repositorio = repositorio, remoto = RemotoVacio, hoy = { hoy }).also { it.uiState.value }

        vm.cocinarReceta(listOf("h", "p", "h"), "Tortilla")

        val e = vm.uiState.first { it.retiradas.size == 2 }
        assertEquals(listOf("Huevos"), e.alimentos.map { it.nombre })
        assertEquals("5 uds", e.alimentos.single().cantidad)
        assertTrue(e.retiradas.all { it.consumida && it.unidades == 1 })
        assertTrue(e.compra.isEmpty())
    }
}
