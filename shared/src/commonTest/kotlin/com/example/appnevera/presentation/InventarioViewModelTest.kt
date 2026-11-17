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
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class InventarioViewModelTest {

    private val hoy = LocalDate.parse("2026-11-13")

    private class RemotoFalso(private val respuestas: Map<String, Alimento>) : AlimentoRemoteDataSource {
        override suspend fun obtenerProductoPorCodigo(codigo: String): Alimento =
            respuestas[codigo] ?: throw ProductoNoEncontradoException(codigo)
    }

    private fun alimento(codigo: String, caducidad: String, nombre: String = "Alimento $codigo") = Alimento(
        id = codigo,
        nombre = nombre,
        codigoBarras = codigo,
        fechaCaducidad = LocalDate.parse(caducidad),
        fechaRegistro = hoy,
    )

    @BeforeTest
    fun prepararMain() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun limpiarMain() {
        Dispatchers.resetMain()
    }

    private fun viewModel(
        vararg productos: Alimento,
        inicial: List<Alimento> = emptyList(),
        compra: List<ItemCompra> = emptyList(),
    ) = InventarioViewModel(
        repositorio = InventarioRepositoryEnMemoria(inicial),
        remoto = RemotoFalso(productos.associateBy { it.codigoBarras }),
        compras = CompraRepositoryEnMemoria(compra),
        hoy = { hoy },
    )

    @Test
    fun agregarAlimentoLoSumaOrdenadoPorCaducidad() = runTest {
        val vm = viewModel(alimento("1", "2026-12-20"), alimento("2", "2026-11-14"))

        vm.agregarAlimento("1")
        vm.agregarAlimento("2")

        val estado = vm.uiState.first { it.alimentos.size == 2 }
        assertEquals(listOf("Alimento 2", "Alimento 1"), estado.alimentos.map { it.nombre })
        assertEquals(listOf("Alimento 2"), estado.proximosACaducar.map { it.nombre })
    }

    @Test
    fun agregarElMismoProductoDosVecesCreaDosEntradas() = runTest {
        val vm = viewModel(alimento("1", "2026-12-20"))

        vm.agregarAlimento("1")
        vm.agregarAlimento("1")

        assertEquals(2, vm.uiState.first { it.alimentos.size == 2 }.alimentos.size)
    }

    @Test
    fun codigoDesconocidoMuestraMensajeYNoAnade() = runTest {
        val vm = viewModel()

        vm.agregarAlimento("999")

        val estado = vm.uiState.first { it.mensaje != null }
        assertEquals("No encontramos el producto 999", estado.mensaje)
        assertEquals(emptyList(), estado.alimentos)
        assertEquals(false, estado.cargando)
    }

    @Test
    fun eliminarAlimentoLoQuita() = runTest {
        val vm = viewModel(inicial = listOf(alimento("1", "2026-12-20")))

        vm.eliminarAlimento("1")

        assertEquals(emptyList(), vm.uiState.first { it.alimentos.isEmpty() }.alimentos)
    }

    @Test
    fun mensajeMostradoLoLimpia() = runTest {
        val vm = viewModel()
        vm.agregarAlimento("999")
        vm.uiState.first { it.mensaje != null }

        vm.mensajeMostrado()

        assertNull(vm.uiState.first { it.mensaje == null }.mensaje)
    }

    @Test
    fun escanearCodigoDejaUnBorradorSinAnadirlo() = runTest {
        val vm = viewModel(alimento("1", "2026-12-20", nombre = "Yogur"))

        vm.escanearCodigo("1")

        val estado = vm.uiState.first { it.borrador is Borrador.Listo }
        assertEquals("Yogur", (estado.borrador as Borrador.Listo).alimento.nombre)
        assertEquals(emptyList(), estado.alimentos)
    }

    @Test
    fun escanearCodigoDesconocidoDejaUnError() = runTest {
        val vm = viewModel()

        vm.escanearCodigo("999")

        val borrador = vm.uiState.first { it.borrador is Borrador.Error }.borrador
        assertEquals("No encontramos el producto 999", (borrador as Borrador.Error).mensaje)
    }

    @Test
    fun confirmarBorradorAplicaCantidadYDiasElegidos() = runTest {
        val vm = viewModel(alimento("1", "2026-12-20", nombre = "Yogur"))
        vm.escanearCodigo("1")
        vm.uiState.first { it.borrador is Borrador.Listo }

        vm.confirmarBorrador(cantidad = 3, diasHastaCaducidad = 5)

        val estado = vm.uiState.first { it.alimentos.size == 1 }
        val anadido = estado.alimentos.single()
        assertEquals("3 uds", anadido.cantidad)
        assertEquals(LocalDate.parse("2026-11-18"), anadido.fechaCaducidad)
        assertIs<Borrador.Ninguno>(estado.borrador)
    }

    @Test
    fun descartarBorradorLoLimpia() = runTest {
        val vm = viewModel(alimento("1", "2026-12-20"))
        vm.escanearCodigo("1")
        vm.uiState.first { it.borrador is Borrador.Listo }

        vm.descartarBorrador()

        assertIs<Borrador.Ninguno>(vm.uiState.first { it.borrador is Borrador.Ninguno }.borrador)
    }

    @Test
    fun consumirReponeEnLaListaDeLaCompra() = runTest {
        val vm = viewModel(inicial = listOf(alimento("1", "2026-12-20", nombre = "Leche")))

        vm.consumir("1", reponer = true)

        val estado = vm.uiState.first { it.alimentos.isEmpty() }
        assertEquals(listOf("Leche"), estado.compra.map { it.nombre })
        assertEquals("Consumido. Lo añadimos a la compra", estado.mensaje)
    }

    @Test
    fun tirarNoApuntaEnLaCompra() = runTest {
        val vm = viewModel(inicial = listOf(alimento("1", "2026-12-20", nombre = "Leche")))

        vm.consumir("1", reponer = false)

        val estado = vm.uiState.first { it.alimentos.isEmpty() }
        assertTrue(estado.compra.isEmpty())
    }

    @Test
    fun comprarUnProductoLoQuitaDeLaListaDeAgotados() = runTest {
        val vm = viewModel(
            alimento("1", "2026-12-20", nombre = "Huevos camperos ×12"),
            compra = listOf(
                ItemCompra("a", "Huevos camperos", "Se acabaron ayer"),
                ItemCompra("b", "Pan de molde", "Quedan 0"),
            ),
        )

        vm.agregarAlimento("1")

        val estado = vm.uiState.first { it.alimentos.size == 1 }
        assertEquals(listOf("Pan de molde"), estado.compra.map { it.nombre })
    }

    @Test
    fun alternarCompraMarcaYDesmarca() = runTest {
        val vm = viewModel(compra = listOf(ItemCompra("a", "Pan", "Quedan 0")))

        vm.alternarCompra("a")
        assertTrue(vm.uiState.first { it.compra.single().marcado }.compra.single().marcado)

        vm.alternarCompra("a")
        assertEquals(false, vm.uiState.first { !it.compra.single().marcado }.compra.single().marcado)
    }

    @Test
    fun consumirParcialDejaElResto() = runTest {
        val pack = alimento("1", "2026-11-20", "Yogur natural").copy(cantidad = "4 uds")
        val vm = viewModel(inicial = listOf(pack))
        vm.uiState.value // suscripción
        vm.consumir("1", reponer = true, unidades = 2)
        val restante = vm.uiState.first { it.alimentos.firstOrNull()?.cantidad == "2 uds" }
        assertEquals(1, restante.alimentos.size)
        assertTrue(restante.compra.isEmpty())
    }

    @Test
    fun anadirTicketGuardaElTotalComoGastoDeHoy() = runTest {
        val vm = viewModel()
        vm.uiState.value // suscripción
        vm.anadirAlimentos(listOf(alimento("1", "2026-11-20")), totalGastado = 52.59)

        val estado = vm.uiState.first { it.gastos.isNotEmpty() }
        assertEquals(52.59, estado.gastos.single().total)
        assertEquals(hoy, estado.gastos.single().fecha)
    }

    @Test
    fun anadirTicketSinTotalNoGuardaGasto() = runTest {
        val vm = viewModel()
        vm.uiState.value
        vm.anadirAlimentos(listOf(alimento("1", "2026-11-20")), totalGastado = null)

        val estado = vm.uiState.first { it.alimentos.isNotEmpty() }
        assertTrue(estado.gastos.isEmpty())
    }
}
