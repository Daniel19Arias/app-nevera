package com.example.appnevera.presentation

import com.example.appnevera.data.AjustesRepositoryEnMemoria
import com.example.appnevera.data.CompraRepositoryEnMemoria
import com.example.appnevera.data.GastoRepositoryEnMemoria
import com.example.appnevera.data.InventarioRepositoryEnMemoria
import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.Gasto
import com.example.appnevera.domain.model.ItemCompra
import com.example.appnevera.domain.model.LineaCompra
import com.example.appnevera.domain.model.Ubicacion
import com.example.appnevera.domain.repository.AlimentoRemoteDataSource
import com.example.appnevera.domain.repository.CompraRepository
import com.example.appnevera.domain.repository.GastoRepository
import com.example.appnevera.domain.repository.InventarioRepository
import com.example.appnevera.domain.repository.ProductoNoEncontradoException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** Escrituras seguidas, fallos a medias y búsqueda de lo "agotado" por palabras. */
@OptIn(ExperimentalCoroutinesApi::class)
class InventarioViewModelConsistenciaTest {

    private val hoy = LocalDate.parse("2026-11-13")

    private object RemotoVacio : AlimentoRemoteDataSource {
        override suspend fun obtenerProductoPorCodigo(codigo: String): Alimento =
            throw ProductoNoEncontradoException(codigo)
    }

    /** Inventario en memoria cuyas actualizaciones tardan: así dos toques seguidos se solapan. */
    private class InventarioLento(inicial: List<Alimento>) : InventarioRepository {
        private val base = InventarioRepositoryEnMemoria(inicial)
        override suspend fun refrescar() = base.refrescar()
        override fun observarInventario() = base.observarInventario()
        override suspend fun obtenerPorId(id: String) = base.obtenerPorId(id)
        override suspend fun anadir(alimento: Alimento) = base.anadir(alimento)
        override suspend fun actualizar(alimento: Alimento) {
            delay(10)
            base.actualizar(alimento)
        }
        override suspend fun eliminar(id: String) = base.eliminar(id)
    }

    /** Gastos que guardan el total pero fallan al guardar las líneas del ticket. */
    private class GastosQueFallanEnLineas : GastoRepository {
        private val base = GastoRepositoryEnMemoria()
        override fun observar() = base.observar()
        override suspend fun refrescar() = base.refrescar()
        override suspend fun anadir(gasto: Gasto) = base.anadir(gasto)
        override suspend fun eliminar(id: String) = base.eliminar(id)
        override suspend fun anadirLineas(lineas: List<LineaCompra>) {
            // Como los repositorios reales, sin líneas no hace ninguna petición y no falla.
            if (lineas.isNotEmpty()) throw IllegalStateException("sin red")
        }
    }

    /** Lista de la compra que no puede guardar nada, como sin conexión. */
    private class CompraSinRed : CompraRepository {
        private val base = CompraRepositoryEnMemoria()
        override fun observar() = base.observar()
        override suspend fun refrescar() = base.refrescar()
        override suspend fun anadir(item: ItemCompra) = throw IllegalStateException("sin red")
        override suspend fun actualizarCantidad(id: String, cantidad: Int) = base.actualizarCantidad(id, cantidad)
        override suspend fun alternarMarcado(id: String) = base.alternarMarcado(id)
        override suspend fun eliminar(id: String) = base.eliminar(id)
    }

    private fun alimento(nombre: String, cantidad: String = "1 ud") = Alimento(
        id = nombre,
        nombre = nombre,
        codigoBarras = "",
        fechaCaducidad = LocalDate.parse("2026-11-20"),
        fechaRegistro = hoy,
        cantidad = cantidad,
    )

    @BeforeTest
    fun prepararMain() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun limpiarMain() {
        Dispatchers.resetMain()
    }

    @Test
    fun dosConsumosSeguidosQuitanDosUnidades() = runTest {
        val vm = InventarioViewModel(
            repositorio = InventarioLento(listOf(alimento("Pack", "4 uds"))),
            remoto = RemotoVacio,
            hoy = { hoy },
        )
        vm.uiState.value // suscripción

        vm.consumir("Pack", reponer = false, unidades = 1)
        vm.consumir("Pack", reponer = false, unidades = 1)
        advanceUntilIdle()

        assertEquals("2 uds", vm.uiState.first { it.alimentos.isNotEmpty() }.alimentos.single().cantidad)
    }

    @Test
    fun siFallaAMediasNoQuedaNadaGuardadoYSePuedeReintentar() = runTest {
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(),
            remoto = RemotoVacio,
            hoy = { hoy },
            gastos = GastosQueFallanEnLineas(),
        )
        vm.uiState.value

        vm.anadirAlimentos(
            listOf(alimento("Leche"), alimento("Yogur")),
            totalGastado = 10.0,
            lineas = listOf(LineaCompra(hoy, "Leche", 1, 5.0)),
        )

        val estado = vm.uiState.first { it.mensaje != null && "No se pudo guardar" in it.mensaje }
        assertTrue(estado.alimentos.isEmpty(), "los alimentos añadidos se retiran")
        assertTrue(estado.gastos.isEmpty(), "el gasto se retira")

        // Tras el fallo se puede volver a intentar (la protección contra doble toque se libera)
        vm.anadirAlimentos(listOf(alimento("Leche")))
        assertEquals(1, vm.uiState.first { it.alimentos.isNotEmpty() }.alimentos.size)
    }

    @Test
    fun comprarEmpanadaNoQuitaElPanDeLaCompra() = runTest {
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(),
            remoto = RemotoVacio,
            compras = CompraRepositoryEnMemoria(listOf(ItemCompra("c1", "Pan", ""))),
            hoy = { hoy },
        )
        vm.uiState.value

        vm.anadirAlimentos(listOf(alimento("Empanada de atún")))

        assertEquals(listOf("Pan"), vm.uiState.first { it.alimentos.isNotEmpty() }.compra.map { it.nombre })
    }

    @Test
    fun comprarPanIntegralQuitaElPanDeLaCompra() = runTest {
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(),
            remoto = RemotoVacio,
            compras = CompraRepositoryEnMemoria(listOf(ItemCompra("c1", "Pan", ""))),
            hoy = { hoy },
        )
        vm.uiState.value

        vm.anadirAlimentos(listOf(alimento("Pan integral")))

        assertTrue(vm.uiState.first { it.alimentos.isNotEmpty() }.compra.isEmpty())
    }

    @Test
    fun soloGuardarElGastoNoMeteProductosEnLaNevera() = runTest {
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(),
            remoto = RemotoVacio,
            hoy = { hoy },
        )
        vm.uiState.value

        vm.anadirSoloGasto(12.5)

        val estado = vm.uiState.first { it.gastos.isNotEmpty() }
        assertEquals(12.5, estado.gastos.single().total)
        assertEquals(hoy, estado.gastos.single().fecha)
        assertTrue(estado.alimentos.isEmpty())
    }

    @Test
    fun soloGuardarElGastoIgnoraImportesNoPositivos() = runTest {
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(),
            remoto = RemotoVacio,
            hoy = { hoy },
        )
        vm.uiState.value

        vm.anadirSoloGasto(0.0)
        vm.anadirSoloGasto(-4.0)
        vm.anadirSoloGasto(3.0)

        assertEquals(listOf(3.0), vm.uiState.first { it.gastos.isNotEmpty() }.gastos.map { it.total })
    }

    @Test
    fun volverALeerLaFechaLaActualiza() = runTest {
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(listOf(alimento("Leche"))),
            remoto = RemotoVacio,
            hoy = { hoy },
        )
        vm.uiState.value

        vm.actualizarFecha("Leche", LocalDate.parse("2026-12-31"))

        val fecha = vm.uiState.first { it.alimentos.single().fechaCaducidad == LocalDate.parse("2026-12-31") }
        assertEquals(1, fecha.alimentos.size)
    }

    @Test
    fun consumirYTirarSeApuntanEnElRegistroDeRetiradas() = runTest {
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(listOf(alimento("Leche"), alimento("Yogur"))),
            remoto = RemotoVacio,
            hoy = { hoy },
        )
        vm.uiState.value

        vm.consumir("Leche", reponer = true)
        vm.consumir("Yogur", reponer = false)

        val retiradas = vm.uiState.first { it.retiradas.size == 2 }.retiradas
        assertEquals(true, retiradas.single { it.nombre == "Leche" }.consumida)
        assertEquals(false, retiradas.single { it.nombre == "Yogur" }.consumida)
        assertEquals(hoy, retiradas.first().fecha)
    }

    @Test
    fun unConsumoParcialApuntaSoloLasUnidadesQuitadas() = runTest {
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(listOf(alimento("Pack", "4 uds"))),
            remoto = RemotoVacio,
            hoy = { hoy },
        )
        vm.uiState.value

        vm.consumir("Pack", reponer = false, unidades = 3)

        assertEquals(3, vm.uiState.first { it.retiradas.isNotEmpty() }.retiradas.single().unidades)
    }

    @Test
    fun elPresupuestoSeGuardaYSeQuita() = runTest {
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(),
            remoto = RemotoVacio,
            hoy = { hoy },
        )
        vm.uiState.value

        vm.guardarPresupuesto(200.0)
        assertEquals(200.0, vm.uiState.first { it.presupuesto != null }.presupuesto)

        vm.guardarPresupuesto(0.0) // no positivo: se quita
        assertNull(vm.uiState.first { it.presupuesto == null }.presupuesto)
    }

    @Test
    fun avisaAlSuperarElPresupuestoDelMes() = runTest {
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(),
            remoto = RemotoVacio,
            hoy = { hoy },
            ajustes = AjustesRepositoryEnMemoria(presupuesto = 50.0),
        )
        vm.uiState.value

        vm.anadirSoloGasto(60.0)

        val aviso = vm.uiState.first { it.mensaje != null }.mensaje
        assertTrue(aviso!!.startsWith("Has superado el presupuesto"), aviso)
    }

    @Test
    fun sinPresupuestoNoHayAvisoDeGasto() = runTest {
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(),
            remoto = RemotoVacio,
            hoy = { hoy },
        )
        vm.uiState.value

        vm.anadirSoloGasto(60.0)

        assertEquals("Gasto guardado en el informe", vm.uiState.first { it.mensaje != null }.mensaje)
    }

    @Test
    fun moverAlCongeladorAmpliaLaCaducidadYSeRecuerda() = runTest {
        val ajustes = AjustesRepositoryEnMemoria()
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(listOf(alimento("Pollo"))),
            remoto = RemotoVacio,
            hoy = { hoy },
            ajustes = ajustes,
        )
        vm.uiState.value

        vm.moverA("Pollo", Ubicacion.CONGELADOR)

        val a = vm.uiState.first { it.alimentos.single().ubicacion == Ubicacion.CONGELADOR }.alimentos.single()
        assertEquals(LocalDate.parse("2027-02-11"), a.fechaCaducidad) // hoy + 90
        assertEquals(Ubicacion.CONGELADOR, ajustes.observarUbicaciones().value["POLLO"])
    }

    @Test
    fun sacarDelCongeladorALaNeveraAcortaLaCaducidad() = runTest {
        val enCongelador = alimento("Pollo").copy(
            ubicacion = Ubicacion.CONGELADOR,
            fechaCaducidad = LocalDate.parse("2027-02-11"),
        )
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(listOf(enCongelador)),
            remoto = RemotoVacio,
            hoy = { hoy },
        )
        vm.uiState.value

        vm.moverA("Pollo", Ubicacion.NEVERA)

        val estado = vm.uiState.first { it.alimentos.single().ubicacion == Ubicacion.NEVERA }
        // Categoría de alimento() × días de vida útil desde hoy (13 nov), no los 90 del congelador
        val esperado = hoy.plus(DatePeriod(days = enCongelador.categoria.diasVidaUtil))
        assertEquals(esperado, estado.alimentos.single().fechaCaducidad)
        assertTrue(estado.mensaje.orEmpty().contains("acortada"))
    }

    @Test
    fun sacarUnCongeladoDelCongeladorDejaUnMargenCorto() = runTest {
        val pizza = alimento("Pizza").copy(
            categoria = Categoria.CONGELADOS,
            ubicacion = Ubicacion.CONGELADOR,
            fechaCaducidad = LocalDate.parse("2027-02-11"),
        )
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(listOf(pizza)),
            remoto = RemotoVacio,
            hoy = { hoy },
        )
        vm.uiState.value

        vm.moverA("Pizza", Ubicacion.NEVERA)

        val a = vm.uiState.first { it.alimentos.single().ubicacion == Ubicacion.NEVERA }.alimentos.single()
        assertEquals(hoy.plus(DatePeriod(days = 3)), a.fechaCaducidad)
    }

    @Test
    fun siLaFechaYaEraMasCortaNoSeAlarga() = runTest {
        val corto = alimento("Pollo").copy(
            ubicacion = Ubicacion.CONGELADOR,
            fechaCaducidad = hoy.plus(DatePeriod(days = 1)),
        )
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(listOf(corto)),
            remoto = RemotoVacio,
            hoy = { hoy },
        )
        vm.uiState.value

        vm.moverA("Pollo", Ubicacion.NEVERA)

        val a = vm.uiState.first { it.alimentos.single().ubicacion == Ubicacion.NEVERA }.alimentos.single()
        assertEquals(hoy.plus(DatePeriod(days = 1)), a.fechaCaducidad)
    }

    @Test
    fun lasLineasDeUnTicketUsanLaUbicacionQueElUsuarioEligioAntes() = runTest {
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(),
            remoto = RemotoVacio,
            hoy = { hoy },
            ajustes = AjustesRepositoryEnMemoria(ubicaciones = mapOf("PIZZA JAMON Y QUESO" to Ubicacion.CONGELADOR)),
        )
        vm.uiState.value

        vm.procesarTicket(listOf("1 PIZZA JAMON Y QUESO 2,50", "TOTAL 2,50"))

        val listo = vm.uiState.first { it.ticket is EstadoTicket.Listo }.ticket as EstadoTicket.Listo
        val a = listo.lineas.single().alimento
        assertEquals(Ubicacion.CONGELADOR, a.ubicacion)
        assertEquals(LocalDate.parse("2027-02-11"), a.fechaCaducidad)
    }

    @Test
    fun cambiarLaUbicacionAlAnadirSeRecuerdaParaLaProximaVez() = runTest {
        val ajustes = AjustesRepositoryEnMemoria()
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(),
            remoto = RemotoVacio,
            hoy = { hoy },
            ajustes = ajustes,
        )
        vm.uiState.value

        vm.anadirAlimentos(listOf(alimento("Pan").copy(ubicacion = Ubicacion.DESPENSA)))
        vm.uiState.first { it.alimentos.isNotEmpty() }

        assertEquals(Ubicacion.DESPENSA, ajustes.observarUbicaciones().value["PAN"])
    }

    @Test
    fun anadirAMano_noDuplicaNiConOtraEscritura() = runTest {
        val vm = InventarioViewModel(repositorio = InventarioRepositoryEnMemoria(), remoto = RemotoVacio, hoy = { hoy })
        vm.uiState.value

        vm.anadirACompra("  Sal ")
        vm.anadirACompra("sal")
        vm.anadirACompra("   ")

        val estado = vm.uiState.first { it.compra.isNotEmpty() }
        assertEquals(listOf("Sal"), estado.compra.map { it.nombre })
        assertEquals("sal ya está en la lista", estado.mensaje)
        assertEquals(false, estado.mensajeEsError)
    }

    @Test
    fun comprarChocolateConLecheNoQuitaLaLecheDeLaCompra() = runTest {
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(),
            remoto = RemotoVacio,
            compras = CompraRepositoryEnMemoria(listOf(ItemCompra("c1", "Leche", ""))),
            hoy = { hoy },
        )
        vm.uiState.value

        vm.anadirAlimentos(listOf(alimento("Chocolate con leche")))

        assertEquals(listOf("Leche"), vm.uiState.first { it.alimentos.isNotEmpty() }.compra.map { it.nombre })
    }

    @Test
    fun comprarLecheEnteraQuitaLecheDeLaCompraAunqueVengaEnPlural() = runTest {
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(),
            remoto = RemotoVacio,
            compras = CompraRepositoryEnMemoria(listOf(ItemCompra("c1", "LECHES", ""))),
            hoy = { hoy },
        )
        vm.uiState.value

        vm.anadirAlimentos(listOf(alimento("Leche entera 1 L")))

        assertTrue(vm.uiState.first { it.alimentos.isNotEmpty() }.compra.isEmpty())
    }

    @Test
    fun siNoSePuedeGuardarElAvisoEsDeError() = runTest {
        val vm = InventarioViewModel(
            repositorio = InventarioRepositoryEnMemoria(),
            remoto = RemotoVacio,
            compras = CompraSinRed(),
            hoy = { hoy },
        )
        vm.uiState.value

        vm.anadirACompra("Sal")

        val estado = vm.uiState.first { it.mensaje != null }
        assertEquals(true, estado.mensajeEsError)
        vm.mensajeMostrado()
        assertEquals(false, vm.uiState.first { it.mensaje == null }.mensajeEsError)
    }
}
