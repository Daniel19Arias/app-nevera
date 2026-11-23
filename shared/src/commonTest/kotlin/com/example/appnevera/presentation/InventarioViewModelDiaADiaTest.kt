package com.example.appnevera.presentation

import com.example.appnevera.data.CompraRepositoryEnMemoria
import com.example.appnevera.data.InventarioRepositoryEnMemoria
import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.ItemCompra
import com.example.appnevera.domain.model.Ubicacion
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
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** Marcar como abierto, apuntar sobras y añadir a la compra lo que falta en una receta. */
@OptIn(ExperimentalCoroutinesApi::class)
class InventarioViewModelDiaADiaTest {

    private val hoy = LocalDate.parse("2026-11-23")

    private object RemotoVacio : AlimentoRemoteDataSource {
        override suspend fun obtenerProductoPorCodigo(codigo: String): Alimento =
            throw ProductoNoEncontradoException(codigo)
    }

    private fun alimento(nombre: String, categoria: Categoria, dias: Int) = Alimento(
        id = nombre,
        nombre = nombre,
        codigoBarras = "",
        categoria = categoria,
        fechaCaducidad = hoy.plus(DatePeriod(days = dias)),
        fechaRegistro = hoy,
    )

    @BeforeTest
    fun prepararMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun limpiarMain() = Dispatchers.resetMain()

    @Test
    fun abrirUnProductoAcortaSuCaducidadSegunLaCategoria() = runTest {
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(listOf(alimento("Yogur", Categoria.LACTEOS, 20))),
            remoto = RemotoVacio,
            hoy = { hoy },
        )
        vm.uiState.value

        vm.marcarAbierto("Yogur")

        val a = vm.uiState.first { it.alimentos.single().fechaCaducidad != hoy.plus(DatePeriod(days = 20)) }.alimentos.single()
        assertEquals(hoy.plus(DatePeriod(days = 4)), a.fechaCaducidad)
    }

    @Test
    fun abrirNuncaAlargaUnaFechaQueYaEraMasCorta() = runTest {
        val corta = alimento("Salmón", Categoria.PESCADO, 0)
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(listOf(corta)),
            remoto = RemotoVacio,
            hoy = { hoy },
        )
        vm.uiState.value

        vm.marcarAbierto("Salmón")

        val estado = vm.uiState.first { it.mensaje != null }
        assertEquals(hoy, estado.alimentos.single().fechaCaducidad)
        assertTrue(estado.mensaje.orEmpty().contains("ya caduca antes"))
    }

    @Test
    fun lasSobrasEntranEnLaNeveraConLosDiasElegidos() = runTest {
        val vm = InventarioViewModel(repositorio = InventarioRepositoryEnMemoria(), remoto = RemotoVacio, hoy = { hoy })
        vm.uiState.value

        vm.anadirSobras("  Lentejas ", 5)
        vm.anadirSobras("   ")

        val a = vm.uiState.first { it.alimentos.isNotEmpty() }.alimentos.single()
        assertEquals("Lentejas (sobras)", a.nombre)
        assertEquals(Ubicacion.NEVERA, a.ubicacion)
        assertEquals(hoy.plus(DatePeriod(days = 5)), a.fechaCaducidad)
    }

    @Test
    fun losDiasDeLasSobrasSeAcotan() = runTest {
        val vm = InventarioViewModel(repositorio = InventarioRepositoryEnMemoria(), remoto = RemotoVacio, hoy = { hoy })
        vm.uiState.value

        vm.anadirSobras("Arroz", 99)

        val a = vm.uiState.first { it.alimentos.isNotEmpty() }.alimentos.single()
        assertEquals(hoy.plus(DatePeriod(days = 7)), a.fechaCaducidad)
    }

    @Test
    fun losFaltantesDeUnaRecetaSeAnadenSinRepetirLoQueYaEsta() = runTest {
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(),
            remoto = RemotoVacio,
            compras = CompraRepositoryEnMemoria(listOf(ItemCompra("c1", "Huevos", ""))),
            hoy = { hoy },
        )
        vm.uiState.value

        vm.anadirFaltantesACompra(listOf("huevos", "Patatas", "Cebolla", "patatas"), "Tortilla de patatas")

        val compra = vm.uiState.first { it.compra.size > 1 }.compra
        assertEquals(listOf("Huevos", "Patatas", "Cebolla"), compra.map { it.nombre })
        assertEquals("Para Tortilla de patatas", compra.last().nota)
    }
}
