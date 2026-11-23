package com.example.appnevera.presentation

import com.example.appnevera.data.AjustesRepositoryEnMemoria
import com.example.appnevera.data.InventarioRepositoryEnMemoria
import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.DatosAlimento
import com.example.appnevera.domain.model.Ubicacion
import com.example.appnevera.domain.repository.AlimentoRemoteDataSource
import com.example.appnevera.domain.repository.ProductoNoEncontradoException
import com.example.appnevera.domain.ticket.ParserTicket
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

/** Alta a mano de un producto sin código o que no está en Open Food Facts. */
@OptIn(ExperimentalCoroutinesApi::class)
class InventarioViewModelAltaManualTest {

    private val hoy = LocalDate.parse("2026-11-23")

    private object RemotoVacio : AlimentoRemoteDataSource {
        override suspend fun obtenerProductoPorCodigo(codigo: String): Alimento =
            throw ProductoNoEncontradoException(codigo)
    }

    @BeforeTest
    fun prepararMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun limpiarMain() = Dispatchers.resetMain()

    private fun vm(ajustes: AjustesRepositoryEnMemoria = AjustesRepositoryEnMemoria()) = InventarioViewModel(
        repositorio = InventarioRepositoryEnMemoria(),
        remoto = RemotoVacio,
        hoy = { hoy },
        ajustes = ajustes,
    ).also { it.uiState.value }

    @Test
    fun elBorradorManualTraeCategoriaCaducidadYUbicacionPropuestas() = runTest {
        val vm = vm()

        vm.borradorManual(DatosAlimento("  Pechuga   de pollo ", 2, Categoria.CARNE), codigo = "8412345678905")

        val b = vm.uiState.first { it.borrador is Borrador.Listo }.borrador as Borrador.Listo
        assertEquals("Pechuga de pollo", b.alimento.nombre)
        assertEquals("8412345678905", b.alimento.codigoBarras)
        assertEquals(Categoria.CARNE, b.alimento.categoria)
        assertEquals(hoy.plus(DatePeriod(days = Categoria.CARNE.diasVidaUtil)), b.alimento.fechaCaducidad)
        assertEquals("2 uds", b.alimento.cantidad)
        assertEquals(Ubicacion.NEVERA, b.alimento.ubicacion)
    }

    @Test
    fun laUbicacionSeProponeSegunElNombre() = runTest {
        val vm = vm()

        vm.borradorManual(DatosAlimento("Arroz", 1, Categoria.OTROS))

        val b = vm.uiState.first { it.borrador is Borrador.Listo }.borrador as Borrador.Listo
        assertEquals(Ubicacion.DESPENSA, b.alimento.ubicacion)
    }

    @Test
    fun laUbicacionAprendidaTienePrioridad() = runTest {
        val vm = vm(AjustesRepositoryEnMemoria(ubicaciones = mapOf("ARROZ" to Ubicacion.NEVERA)))

        vm.borradorManual(DatosAlimento("Arroz", 1, Categoria.OTROS))

        val b = vm.uiState.first { it.borrador is Borrador.Listo }.borrador as Borrador.Listo
        assertEquals(Ubicacion.NEVERA, b.alimento.ubicacion)
    }

    @Test
    fun unNombreVacioNoCreaBorrador() = runTest {
        val vm = vm()

        vm.borradorManual(DatosAlimento("   ", 1, Categoria.OTROS))

        assertTrue(vm.uiState.first().borrador is Borrador.Ninguno)
    }

    @Test
    fun alConfirmarElProductoEntraEnLaNevera() = runTest {
        val vm = vm()
        vm.borradorManual(DatosAlimento("Pan de pueblo", 1, Categoria.OTROS))

        vm.confirmarBorrador(cantidad = 2, diasHastaCaducidad = 2, ubicacion = Ubicacion.NEVERA)

        val a = vm.uiState.first { it.alimentos.isNotEmpty() }.alimentos.single()
        assertEquals("Pan de pueblo", a.nombre)
        assertEquals("2 uds", a.cantidad)
        assertEquals(hoy.plus(DatePeriod(days = 2)), a.fechaCaducidad)
    }

    @Test
    fun laCategoriaSeSugiereAPartirDelNombre() {
        assertEquals(Categoria.LACTEOS, ParserTicket.categoriaDe("Yogur natural"))
        assertEquals(null, ParserTicket.categoriaDe("Papel de cocina"))
    }
}
