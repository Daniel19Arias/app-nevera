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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class InventarioViewModelTicketTest {

    private val hoy = LocalDate.parse("2026-11-13")

    private val remotoVacio = object : AlimentoRemoteDataSource {
        override suspend fun obtenerProductoPorCodigo(codigo: String): Alimento =
            throw ProductoNoEncontradoException(codigo)
    }

    private val filasTicket = listOf(
        "MERCADONA, S.A.",
        "1 LECHE ENTERA 1L 0,89",
        "2 YOGUR NATURAL 1,35 2,70",
        "1 DETERGENTE ROPA 6,99",
        "TOTAL (€) 3,59",
    )

    @BeforeTest
    fun prepararMain() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun limpiarMain() {
        Dispatchers.resetMain()
    }

    private fun viewModel(compra: List<ItemCompra> = emptyList()) = InventarioViewModel(
        repositorio = InventarioRepositoryEnMemoria(),
        remoto = remotoVacio,
        compras = CompraRepositoryEnMemoria(compra),
        hoy = { hoy },
    )

    @Test
    fun leerUnTicketDejaLasLineasPendientesDeRevisar() = runTest {
        val vm = viewModel()

        vm.ticketLeyendo()
        assertIs<EstadoTicket.Leyendo>(vm.uiState.first { it.ticket is EstadoTicket.Leyendo }.ticket)

        vm.procesarTicket(filasTicket)

        val listo = vm.uiState.first { it.ticket is EstadoTicket.Listo }.ticket as EstadoTicket.Listo
        assertEquals(listOf("Leche entera 1l", "Yogur natural"), listo.lineas.map { it.alimento.nombre })
        assertEquals("3,59 €", listo.total)
        // Aún no se ha añadido nada a la nevera
        assertEquals(emptyList(), vm.uiState.first().alimentos)
    }

    @Test
    fun unaLecturaFallidaMuestraUnError() = runTest {
        val vm = viewModel()

        vm.procesarTicket(null)

        assertIs<EstadoTicket.Error>(vm.uiState.first { it.ticket is EstadoTicket.Error }.ticket)
    }

    @Test
    fun unTicketSinAlimentosMuestraUnError() = runTest {
        val vm = viewModel()

        vm.procesarTicket(listOf("MERCADONA, S.A.", "TOTAL (€) 0,00", "GRACIAS"))

        val error = vm.uiState.first { it.ticket is EstadoTicket.Error }.ticket as EstadoTicket.Error
        assertEquals(true, "No encontramos alimentos" in error.mensaje)
    }

    @Test
    fun anadirLasLineasDelTicketLasGuardaYLimpiaElEstado() = runTest {
        val vm = viewModel(compra = listOf(ItemCompra("c1", "Leche", "Se acabó")))
        vm.procesarTicket(filasTicket)
        val listo = vm.uiState.first { it.ticket is EstadoTicket.Listo }.ticket as EstadoTicket.Listo

        vm.anadirAlimentos(listo.lineas.map { it.alimento })

        val estado = vm.uiState.first { it.alimentos.size == 2 }
        assertEquals(setOf("Leche entera 1l", "Yogur natural"), estado.alimentos.map { it.nombre }.toSet())
        assertIs<EstadoTicket.Ninguno>(estado.ticket)
        // La leche que estaba "agotada" ya no hace falta comprarla
        assertEquals(emptyList(), estado.compra)
    }

    @Test
    fun descartarElTicketLoLimpia() = runTest {
        val vm = viewModel()
        vm.procesarTicket(filasTicket)
        vm.uiState.first { it.ticket is EstadoTicket.Listo }

        vm.descartarTicket()

        assertIs<EstadoTicket.Ninguno>(vm.uiState.first { it.ticket is EstadoTicket.Ninguno }.ticket)
    }
}
