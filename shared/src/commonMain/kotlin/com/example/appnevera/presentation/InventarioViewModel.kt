package com.example.appnevera.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.appnevera.data.CompraRepositoryEnMemoria
import com.example.appnevera.data.GastoRepositoryEnMemoria
import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.Gasto
import com.example.appnevera.domain.model.LineaCompra
import com.example.appnevera.domain.model.ItemCompra
import com.example.appnevera.domain.model.fechaDeHoy
import com.example.appnevera.domain.model.nuevoId
import com.example.appnevera.domain.model.textoUnidades
import com.example.appnevera.domain.model.unidades
import com.example.appnevera.domain.repository.AlimentoRemoteDataSource
import com.example.appnevera.domain.repository.CompraRepository
import com.example.appnevera.domain.repository.GastoRepository
import com.example.appnevera.domain.repository.InventarioRepository
import com.example.appnevera.domain.repository.ProductoNoEncontradoException
import com.example.appnevera.domain.ticket.ParserTicket
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

class InventarioViewModel(
    private val repositorio: InventarioRepository,
    private val remoto: AlimentoRemoteDataSource,
    private val compras: CompraRepository = CompraRepositoryEnMemoria(),
    mensajeInicial: String? = null,
    private val hoy: () -> LocalDate = ::fechaDeHoy,
    private val gastos: GastoRepository = GastoRepositoryEnMemoria(),
) : ViewModel() {

    private val cargando = MutableStateFlow(false)
    private val mensaje = MutableStateFlow(mensajeInicial)
    private val borrador = MutableStateFlow<Borrador>(Borrador.Ninguno)
    private val ticket = MutableStateFlow<EstadoTicket>(EstadoTicket.Ninguno)
    private var escaneoJob: Job? = null

    /** Estado de la pantalla. El repositorio garantiza el orden por caducidad más próxima. */
    val uiState: StateFlow<InventarioUiState> = combine(
        repositorio.observarInventario(),
        compras.observar(),
        combine(borrador, ticket, gastos.observar()) { b, t, g -> Triple(b, t, g) },
        cargando,
        mensaje,
    ) { alimentos, itemsCompra, (borradorActual, ticketActual, gastosActuales), estaCargando, mensajeActual ->
        InventarioUiState(
            alimentos = alimentos,
            compra = itemsCompra,
            gastos = gastosActuales,
            borrador = borradorActual,
            ticket = ticketActual,
            cargando = estaCargando,
            mensaje = mensajeActual,
            hoy = hoy(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InventarioUiState(hoy = hoy()),
    )

    init {
        cargarDatos()
    }

    /** Descarga el inventario y la lista de la compra desde su origen. */
    fun cargarDatos() {
        viewModelScope.launch {
            cargando.value = true
            try {
                repositorio.refrescar()
                compras.refrescar()
                gastos.refrescar()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mensaje.value = "No se pudieron cargar tus datos. Revisa tu conexión"
            } finally {
                cargando.value = false
            }
        }
    }

    /** Consulta el producto en Open Food Facts y lo añade directamente a la nevera. */
    fun agregarAlimento(codigo: String) {
        if (cargando.value) return

        viewModelScope.launch {
            cargando.value = true
            try {
                incorporar(listOf(remoto.obtenerProductoPorCodigo(codigo)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mensaje.value = mensajeDeError(e)
            } finally {
                cargando.value = false
            }
        }
    }

    /** Consulta el código y deja el resultado como [Borrador] para que el usuario lo confirme. */
    fun escanearCodigo(codigo: String) {
        escaneoJob?.cancel()
        borrador.value = Borrador.Buscando
        escaneoJob = viewModelScope.launch {
            borrador.value = try {
                Borrador.Listo(remoto.obtenerProductoPorCodigo(codigo))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Borrador.Error(mensajeDeError(e))
            }
        }
    }

    /** Añade el borrador a la nevera con la cantidad y los días de caducidad elegidos. */
    fun confirmarBorrador(cantidad: Int, diasHastaCaducidad: Int) {
        val listo = borrador.value as? Borrador.Listo ?: return
        val alimento = listo.alimento.copy(
            cantidad = if (cantidad == 1) "1 ud" else "$cantidad uds",
            fechaCaducidad = hoy().plus(DatePeriod(days = diasHastaCaducidad)),
        )
        borrador.value = Borrador.Ninguno
        guardando { incorporar(listOf(alimento)) }
    }

    fun descartarBorrador() {
        escaneoJob?.cancel()
        borrador.value = Borrador.Ninguno
    }

    /** La cámara está leyendo el ticket. */
    fun ticketLeyendo() {
        ticket.value = EstadoTicket.Leyendo
    }

    /**
     * Interpreta las filas de texto que el OCR sacó de un ticket. [filas] es null si
     * la lectura falló (sin cámara, sin texto, error del OCR...).
     */
    fun procesarTicket(filas: List<String>?) {
        if (filas == null) {
            ticket.value = EstadoTicket.Error("No se pudo leer el ticket. Prueba con más luz y el ticket bien plano.")
            return
        }
        val resultado = ParserTicket.parsear(filas, hoy())
        ticket.value = if (resultado.lineas.isEmpty()) {
            EstadoTicket.Error("No encontramos alimentos en el ticket. Asegúrate de que se vea entero y bien enfocado.", filas)
        } else {
            EstadoTicket.Listo(resultado.lineas, resultado.total, filas, resultado.totalImporte)
        }
    }

    fun descartarTicket() {
        ticket.value = EstadoTicket.Ninguno
    }

    /**
     * Añade varios alimentos de una vez (p. ej. las líneas de un ticket). Si se indica [totalGastado]
     * (el total del ticket, que el usuario puede corregir) se apunta como gasto del día para el informe mensual.
     */
    fun anadirAlimentos(
        alimentos: List<Alimento>,
        totalGastado: Double? = null,
        lineas: List<LineaCompra> = emptyList(),
    ) {
        if (alimentos.isEmpty()) return
        ticket.value = EstadoTicket.Ninguno
        guardando {
            incorporar(alimentos)
            if (totalGastado != null && totalGastado > 0.0) {
                gastos.anadir(Gasto(id = nuevoId(), fecha = hoy(), total = totalGastado))
            }
            gastos.anadirLineas(lineas)
        }
    }

    /** Quita un gasto del informe (p. ej. si se guardó un total mal leído). */
    fun eliminarGasto(id: String) {
        guardando { gastos.eliminar(id) }
    }

    fun eliminarAlimento(id: String) {
        guardando { repositorio.eliminar(id) }
    }

    /**
     * Retira un alimento de la nevera. Si [reponer] es true (se consumió) se apunta
     * en la lista de la compra; si no (se tiró) simplemente se retira.
     */
    fun consumir(id: String, reponer: Boolean, unidades: Int = Int.MAX_VALUE) {
        guardando {
            val alimento = repositorio.obtenerPorId(id) ?: return@guardando
            val total = alimento.unidades()
            val quitar = unidades.coerceAtLeast(1)
            if (quitar < total) {
                // Consumo parcial: se queda el resto en la nevera (p. ej. pack de 4 → x2).
                repositorio.actualizar(alimento.copy(cantidad = textoUnidades(total - quitar)))
                mensaje.value = if (reponer) "Consumido: quedan ${total - quitar}" else "Retirado: quedan ${total - quitar}"
                return@guardando
            }
            repositorio.eliminar(id)
            if (reponer && compras.observar().first().none { it.nombre == alimento.nombre }) {
                compras.anadir(
                    ItemCompra(
                        id = nuevoId(),
                        nombre = alimento.nombre,
                        nota = "Marcado como consumido",
                    ),
                )
            }
            mensaje.value = if (reponer) "Consumido. Lo añadimos a la compra" else "Producto retirado"
        }
    }

    fun alternarCompra(id: String) {
        guardando { compras.alternarMarcado(id) }
    }

    /** Quita un artículo de la lista de la compra (no se quiere comprar). */
    fun quitarDeCompra(id: String) {
        guardando { compras.eliminar(id) }
    }

    /** Vacía de la lista los artículos ya comprados (marcados). */
    fun vaciarComprados() {
        guardando { compras.observar().first().filter { it.marcado }.forEach { compras.eliminar(it.id) } }
    }

    /** La UI llama a esto una vez mostrado el mensaje, para no repetirlo. */
    fun mensajeMostrado() {
        mensaje.value = null
    }

    /** Ejecuta una operación de escritura y avisa al usuario si no se pudo guardar. */
    private fun guardando(operacion: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                operacion()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mensaje.value = "No se pudo guardar el cambio. Revisa tu conexión"
            }
        }
    }

    private suspend fun incorporar(alimentos: List<Alimento>) {
        // Cada alimento recibe un id propio para poder añadir el mismo producto varias veces.
        val nuevos = alimentos.map { it.copy(id = nuevoId()) }
        nuevos.forEach { repositorio.anadir(it) }

        // Lo que acabamos de comprar deja de estar "agotado".
        compras.observar().first()
            .filter { item ->
                val clave = item.nombre.lowercase().substringBefore(' ')
                nuevos.any { it.nombre.lowercase().contains(clave) }
            }
            .forEach { compras.eliminar(it.id) }

        mensaje.value = if (nuevos.size == 1) {
            "${nuevos.first().nombre} añadido"
        } else {
            "${nuevos.size} productos añadidos"
        }
    }

    private fun mensajeDeError(e: Exception): String = when (e) {
        is ProductoNoEncontradoException -> "No encontramos el producto ${e.codigo}"
        is IllegalArgumentException -> "Código de barras no válido"
        else -> "No se pudo consultar el producto. Revisa tu conexión"
    }
}
