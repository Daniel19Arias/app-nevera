package com.example.appnevera.presentation

import com.example.appnevera.data.InventarioRepositoryEnMemoria
import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.DatosAlimento
import com.example.appnevera.domain.model.Ubicacion
import com.example.appnevera.domain.repository.AlimentoRemoteDataSource
import com.example.appnevera.domain.repository.ProductoNoEncontradoException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate

/** Editar nombre, unidades y categoría de un alimento. */
@OptIn(ExperimentalCoroutinesApi::class)
class InventarioViewModelEdicionTest {

    private val hoy = LocalDate.parse("2026-11-23")

    private object RemotoVacio : AlimentoRemoteDataSource {
        override suspend fun obtenerProductoPorCodigo(codigo: String): Alimento =
            throw ProductoNoEncontradoException(codigo)
    }

    private val leche = Alimento(
        id = "leche",
        nombre = "Leche",
        codigoBarras = "123",
        categoria = Categoria.OTROS,
        fechaCaducidad = LocalDate.parse("2026-12-01"),
        fechaRegistro = hoy,
        cantidad = "2 uds",
        ubicacion = Ubicacion.DESPENSA,
    )

    @BeforeTest
    fun prepararMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun limpiarMain() = Dispatchers.resetMain()

    private fun vm(vararg a: Alimento) =
        InventarioViewModel(repositorio = InventarioRepositoryEnMemoria(a.toList()), remoto = RemotoVacio, hoy = { hoy })
            .also { it.uiState.value }

    @Test
    fun editaNombreUnidadesYCategoriaYConservaElResto() = runTest {
        val vm = vm(leche)

        vm.editarAlimento("leche", DatosAlimento("  Leche   sin lactosa ", 3, Categoria.LACTEOS))

        val a = vm.uiState.first { it.alimentos.single().nombre != "Leche" }.alimentos.single()
        assertEquals("Leche sin lactosa", a.nombre)
        assertEquals("3 uds", a.cantidad)
        assertEquals(Categoria.LACTEOS, a.categoria)
        assertEquals(leche.fechaCaducidad, a.fechaCaducidad)
        assertEquals(Ubicacion.DESPENSA, a.ubicacion)
        assertEquals("123", a.codigoBarras)
    }

    @Test
    fun siNoSeTocanLasUnidadesNoSePisaLaCantidadEnTexto() = runTest {
        val vm = vm(leche.copy(cantidad = "1 bandeja"))

        vm.editarAlimento("leche", DatosAlimento("Leche", 1, Categoria.LACTEOS))

        assertEquals("1 bandeja", vm.uiState.first { it.alimentos.single().categoria == Categoria.LACTEOS }.alimentos.single().cantidad)
    }

    @Test
    fun noAceptaNombreVacioNiUnidadesFueraDeRango() = runTest {
        val vm = vm(leche)

        vm.editarAlimento("leche", DatosAlimento("   ", 5, Categoria.CARNE))
        vm.editarAlimento("leche", DatosAlimento("Leche", 500, Categoria.OTROS))

        assertEquals("99 uds", vm.uiState.first { it.alimentos.single().cantidad == "99 uds" }.alimentos.single().cantidad)
        assertEquals("Leche", vm.uiState.value.alimentos.single().nombre)
        assertEquals(Categoria.OTROS, vm.uiState.value.alimentos.single().categoria)
    }

    @Test
    fun conUnIdQueNoExisteNoHaceNada() = runTest {
        val vm = vm(leche)

        vm.editarAlimento("otro", DatosAlimento("X", 1, Categoria.CARNE))

        assertEquals(leche, vm.uiState.first { it.alimentos.isNotEmpty() }.alimentos.single())
    }
}
