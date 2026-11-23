package com.example.appnevera.presentation

import com.example.appnevera.data.InventarioRepositoryEnMemoria
import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.repository.AlimentoRemoteDataSource
import com.example.appnevera.domain.repository.ProductoNoEncontradoException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate

/** Qué fechas de caducidad se leyeron del envase y cuáles son estimaciones. */
@OptIn(ExperimentalCoroutinesApi::class)
class InventarioViewModelFechaLeidaTest {

    private val hoy = LocalDate.parse("2026-11-23")

    private object RemotoVacio : AlimentoRemoteDataSource {
        override suspend fun obtenerProductoPorCodigo(codigo: String): Alimento =
            throw ProductoNoEncontradoException(codigo)
    }

    private fun alimento(nombre: String) = Alimento(
        id = nombre, nombre = nombre, codigoBarras = "", fechaCaducidad = LocalDate.parse("2026-12-01"), fechaRegistro = hoy,
    )

    @BeforeTest
    fun prepararMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun limpiarMain() = Dispatchers.resetMain()

    private fun vm(vararg a: Alimento) =
        InventarioViewModel(repositorio = InventarioRepositoryEnMemoria(a.toList()), remoto = RemotoVacio, hoy = { hoy })
            .also { it.uiState.value }

    @Test
    fun unAlimentoNuevoTraeLaFechaSinLeer() {
        assertFalse(alimento("Leche").fechaLeida)
    }

    @Test
    fun volverALeerLaFechaLaMarcaComoLeida() = runTest {
        val vm = vm(alimento("Leche"))

        vm.actualizarFecha("Leche", LocalDate.parse("2027-01-15"))

        val a = vm.uiState.first { it.alimentos.single().fechaLeida }.alimentos.single()
        assertEquals(LocalDate.parse("2027-01-15"), a.fechaCaducidad)
    }

    @Test
    fun confirmarLaFechaEstimadaLaMarcaSinCambiarla() = runTest {
        val vm = vm(alimento("Leche"))

        vm.confirmarFecha("Leche")

        val a = vm.uiState.first { it.alimentos.single().fechaLeida }.alimentos.single()
        assertEquals(LocalDate.parse("2026-12-01"), a.fechaCaducidad)
    }

    private class RemotoConUnProducto(private val producto: Alimento) : AlimentoRemoteDataSource {
        override suspend fun obtenerProductoPorCodigo(codigo: String): Alimento = producto
    }

    @Test
    fun alAnadirConLaFechaLeidaDelEnvaseQuedaMarcadaYSinLeerNo() = runTest {
        for (leida in listOf(true, false)) {
            val vm = InventarioViewModel(
                repositorio = InventarioRepositoryEnMemoria(),
                remoto = RemotoConUnProducto(alimento("Yogur")),
                hoy = { hoy },
            )
            vm.uiState.value
            vm.escanearCodigo("8412345678905")
            vm.uiState.first { it.borrador is Borrador.Listo }

            vm.confirmarBorrador(cantidad = 1, diasHastaCaducidad = 10, fechaLeida = leida)

            assertEquals(leida, vm.uiState.first { it.alimentos.isNotEmpty() }.alimentos.single().fechaLeida)
        }
    }
}
