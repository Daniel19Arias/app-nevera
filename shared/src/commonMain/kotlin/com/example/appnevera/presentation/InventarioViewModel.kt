package com.example.appnevera.presentation

import com.example.appnevera.domain.recetas.aReceta
import com.example.appnevera.domain.recetas.faltantesDelPlan
import com.example.appnevera.domain.recetas.CATALOGO_RECETAS
import com.example.appnevera.domain.recetas.MAX_RECETAS_PROPIAS
import com.example.appnevera.domain.recetas.RecetaPropia
import com.example.appnevera.domain.avisos.ConfigAvisos
import com.example.appnevera.data.AjustesRepositoryEnMemoria
import com.example.appnevera.data.RetiradaRepositoryEnMemoria
import com.example.appnevera.domain.gastos.EstadoPresupuesto
import com.example.appnevera.domain.gastos.estadoPresupuesto
import com.example.appnevera.domain.gastos.formatearEuros
import com.example.appnevera.domain.gastos.resumenDe
import com.example.appnevera.domain.model.Retirada
import com.example.appnevera.domain.model.Ubicacion
import com.example.appnevera.domain.model.claveUbicacion
import com.example.appnevera.domain.model.diasTrasDescongelar
import com.example.appnevera.domain.model.sugerirUbicacion
import com.example.appnevera.domain.repository.AjustesRepository
import com.example.appnevera.domain.repository.RetiradaRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.appnevera.data.CompraRepositoryEnMemoria
import com.example.appnevera.data.GastoRepositoryEnMemoria
import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.compra.alimentoDeCompra
import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.DatosAlimento
import com.example.appnevera.domain.model.limpiarNombre
import com.example.appnevera.domain.model.DIAS_SOBRAS_POR_DEFECTO
import com.example.appnevera.domain.model.MAX_DIAS_SOBRAS
import com.example.appnevera.domain.model.diasTrasAbrir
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    private val retiradas: RetiradaRepository = RetiradaRepositoryEnMemoria(),
    private val ajustes: AjustesRepository = AjustesRepositoryEnMemoria(),
) : ViewModel() {

    private val cargando = MutableStateFlow(false)
    private val mensaje = Avisos(mensajeInicial)
    private val borrador = MutableStateFlow<Borrador>(Borrador.Ninguno)
    private val ticket = MutableStateFlow<EstadoTicket>(EstadoTicket.Ninguno)
    // Las escrituras van de una en una: dos toques seguidos leerían el mismo estado y se pisarían.
    private val escritura = Mutex()
    private var anadiendoTicket = false
    // Lo último que se consumió o tiró, mientras se pueda deshacer
    private val deshacerPendiente = MutableStateFlow<Deshacer?>(null)
    // Lo último que falló, para ofrecer "Reintentar" en el aviso de error
    private val reintento = MutableStateFlow<(() -> Unit)?>(null)
    private var escaneoJob: Job? = null

    /** Estado de la pantalla. El repositorio garantiza el orden por caducidad más próxima. */
    val uiState: StateFlow<InventarioUiState> = combine(
        repositorio.observarInventario(),
        compras.observar(),
        combine(
            borrador,
            ticket,
            combine(gastos.observar(), gastos.observarLineas(), ::Pair),
            combine(retiradas.observar(), ajustes.observarBasicos(), ajustes.observarRecetasFavoritas(), ::Triple),
            ajustes.observarPresupuesto(),
            ::EstadoExtra,
        ),
        combine(cargando, mensaje.flow, deshacerPendiente, reintento) { c, a, d, r -> EstadoAvisos(c, a, d, r != null) },
    ) { alimentos, itemsCompra, extra, (estaCargando, aviso, paraDeshacer, hayReintento) ->
        InventarioUiState(
            alimentos = alimentos,
            compra = itemsCompra,
            gastos = extra.gastos.first,
            lineasCompra = extra.gastos.second,
            retiradas = extra.retiradas.first,
            basicos = extra.retiradas.second,
            recetasFavoritas = extra.retiradas.third,
            presupuesto = extra.presupuesto,
            borrador = extra.borrador,
            ticket = extra.ticket,
            cargando = estaCargando,
            mensaje = aviso?.texto,
            mensajeEsError = aviso?.error == true,
            deshacerDisponible = paraDeshacer != null,
            reintentarDisponible = hayReintento,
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
                retiradas.refrescar()
                ajustes.refrescar()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reintento.value = { cargarDatos() }
                mensaje.error("No se pudieron cargar tus datos. Revisa tu conexión")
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
                mensaje.error(mensajeDeError(e))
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
                Borrador.Listo(conUbicacionAprendida(remoto.obtenerProductoPorCodigo(codigo)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Borrador.Error(mensajeDeError(e))
            }
        }
    }

    /** Añade el borrador a la nevera con la cantidad y los días de caducidad elegidos. */
    fun confirmarBorrador(
        cantidad: Int,
        diasHastaCaducidad: Int,
        ubicacion: Ubicacion = Ubicacion.NEVERA,
        fechaLeida: Boolean = false,
    ) {
        val listo = borrador.value as? Borrador.Listo ?: return
        val alimento = listo.alimento.copy(
            cantidad = if (cantidad == 1) "1 ud" else "$cantidad uds",
            fechaCaducidad = hoy().plus(DatePeriod(days = diasHastaCaducidad)),
            ubicacion = ubicacion,
            fechaLeida = fechaLeida,
        )
        borrador.value = Borrador.Ninguno
        guardando {
            incorporar(listOf(alimento))
            recordarCambiosDeUbicacion(listOf(alimento))
        }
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
            val lineas = resultado.lineas.map { it.copy(alimento = conUbicacionAprendida(it.alimento)) }
            EstadoTicket.Listo(lineas, resultado.total, filas, resultado.totalImporte)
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
        if (alimentos.isEmpty() || anadiendoTicket) return
        anadiendoTicket = true
        guardando {
            try {
                // Todo o nada: si algo falla se deshace lo ya guardado y el ticket sigue en pantalla,
                // así que reintentar no duplica alimentos ni gastos.
                val gasto = totalGastado?.takeIf { it > 0.0 }?.let { Gasto(id = nuevoId(), fecha = hoy(), total = it) }
                var nuevos: List<Alimento> = emptyList()
                try {
                    gasto?.let { gastos.anadir(it) }
                    nuevos = incorporar(alimentos)
                    gastos.anadirLineas(lineas.map { it.copy(gastoId = gasto?.id) })
                    recordarCambiosDeUbicacion(alimentos)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    nuevos.forEach { runCatching { repositorio.eliminar(it.id) } }
                    gasto?.let { runCatching { gastos.eliminar(it.id) } }
                    throw e
                }
                ticket.value = EstadoTicket.Ninguno
                avisoPresupuesto()?.let { mensaje.value = it }
            } finally {
                anadiendoTicket = false
            }
        }
    }

    /** Guarda solo el total de un ticket como gasto del día, sin añadir ningún producto a la nevera. */
    fun anadirSoloGasto(total: Double) {
        if (total <= 0.0 || anadiendoTicket) return
        anadiendoTicket = true
        guardando {
            try {
                gastos.anadir(Gasto(id = nuevoId(), fecha = hoy(), total = total))
                ticket.value = EstadoTicket.Ninguno
                mensaje.value = avisoPresupuesto() ?: "Gasto guardado en el informe"
            } finally {
                anadiendoTicket = false
            }
        }
    }

    /** Cambia la fecha de caducidad de un alimento (p. ej. tras volver a leerla con la cámara). */
    fun actualizarFecha(id: String, fecha: LocalDate) {
        guardando {
            val alimento = repositorio.obtenerPorId(id) ?: return@guardando
            repositorio.actualizar(alimento.copy(fechaCaducidad = fecha, fechaLeida = true))
            mensaje.value = "Fecha de caducidad actualizada"
        }
    }

    /**
     * Cambia un alimento de sitio. Al pasarlo al congelador o a la despensa la caducidad se amplía
     * hasta la vida útil de ese sitio. Al sacarlo del congelador a la nevera se acorta a lo que dura
     * un producto descongelado (nunca se alarga). Recuerda la elección para la próxima compra.
     */
    fun moverA(id: String, ubicacion: Ubicacion) {
        guardando {
            val alimento = repositorio.obtenerPorId(id) ?: return@guardando
            if (alimento.ubicacion == ubicacion) return@guardando
            val minima = hoy().plus(DatePeriod(days = ubicacion.diasMinimos))
            val ampliar = ubicacion.diasMinimos > 0 && alimento.fechaCaducidad < minima
            val descongelando = alimento.ubicacion == Ubicacion.CONGELADOR && ubicacion == Ubicacion.NEVERA
            val tope = hoy().plus(DatePeriod(days = diasTrasDescongelar(alimento.categoria)))
            val acortar = descongelando && alimento.fechaCaducidad > tope
            val nuevaFecha = when {
                ampliar -> minima
                acortar -> tope
                else -> alimento.fechaCaducidad
            }
            repositorio.actualizar(alimento.copy(ubicacion = ubicacion, fechaCaducidad = nuevaFecha))
            recordarUbicacion(alimento.nombre, ubicacion)
            mensaje.value = "Movido a ${ubicacion.etiqueta}" + when {
                ampliar -> ". Caducidad ampliada"
                acortar -> ". Caducidad acortada: una vez descongelado dura poco"
                else -> ""
            }
        }
    }

    /**
     * Marca un producto como abierto: su caducidad pasa a lo que dura abierto según su categoría.
     * Nunca la alarga: si ya caducaba antes, se queda como estaba.
     */
    fun marcarAbierto(id: String) {
        guardando {
            val alimento = repositorio.obtenerPorId(id) ?: return@guardando
            val tope = hoy().plus(DatePeriod(days = diasTrasAbrir(alimento.categoria)))
            if (alimento.fechaCaducidad <= tope) {
                mensaje.value = "${alimento.nombre} ya caduca antes de ese plazo"
                return@guardando
            }
            repositorio.actualizar(alimento.copy(fechaCaducidad = tope))
            val dias = diasTrasAbrir(alimento.categoria)
            mensaje.value = "Abierto: caduca en $dias ${if (dias == 1) "día" else "días"}"
        }
    }

    /** El usuario confirma que la fecha estimada es correcta: deja de aparecer en "Sin fecha leída". */
    fun confirmarFecha(id: String) {
        guardando {
            val alimento = repositorio.obtenerPorId(id) ?: return@guardando
            if (alimento.fechaLeida) return@guardando
            repositorio.actualizar(alimento.copy(fechaLeida = true))
            mensaje.value = "Fecha confirmada"
        }
    }

    /**
     * Corrige el nombre, las unidades y la categoría de un alimento. Conserva su fecha, su ubicación y
     * el resto de datos. Un nombre vacío no se admite; las unidades van de 1 a 99.
     */
    fun editarAlimento(id: String, datos: DatosAlimento) {
        val nombre = limpiarNombre(datos.nombre)
        if (nombre.isEmpty()) return
        guardando {
            val alimento = repositorio.obtenerPorId(id) ?: return@guardando
            val unidades = datos.unidades.coerceIn(1, 99)
            repositorio.actualizar(
                alimento.copy(
                    nombre = nombre,
                    // "1 bandeja" o "500 g" no se pisan si el usuario no toca las unidades
                    cantidad = if (unidades == alimento.unidades()) alimento.cantidad else textoUnidades(unidades),
                    categoria = datos.categoria,
                ),
            )
            mensaje.value = "$nombre actualizado"
        }
    }

    /** Apunta comida cocinada que sobra: va a la nevera y caduca en [dias] días (1..[MAX_DIAS_SOBRAS]). */
    fun anadirSobras(nombre: String, dias: Int = DIAS_SOBRAS_POR_DEFECTO) {
        val limpio = nombre.trim().replace(Regex("\\s+"), " ").take(50)
        if (limpio.isEmpty()) return
        guardando {
            val hoyLocal = hoy()
            repositorio.anadir(
                Alimento(
                    id = nuevoId(),
                    nombre = "$limpio (sobras)",
                    codigoBarras = "",
                    categoria = Categoria.OTROS,
                    fechaCaducidad = hoyLocal.plus(DatePeriod(days = dias.coerceIn(1, MAX_DIAS_SOBRAS))),
                    fechaRegistro = hoyLocal,
                    ubicacion = Ubicacion.NEVERA,
                ),
            )
            mensaje.value = "Sobras de $limpio apuntadas"
        }
    }

    /** Añade a la lista de la compra los ingredientes que faltan para una receta; no repite lo que ya está. */
    fun anadirFaltantesACompra(ingredientes: List<String>, receta: String) {
        guardando {
            val existentes = compras.observar().first().map { claveUbicacion(it.nombre) }.toMutableSet()
            var nuevos = 0
            for (nombre in ingredientes.map { it.trim() }.filter { it.isNotEmpty() }) {
                if (existentes.add(claveUbicacion(nombre))) {
                    compras.anadir(ItemCompra(id = nuevoId(), nombre = nombre, nota = "Para $receta"))
                    nuevos++
                }
            }
            mensaje.value = if (nuevos == 0) "Ya está todo en la lista" else "$nuevos añadidos a la compra"
        }
    }

    /**
     * Prepara un producto escrito a mano (no está en Open Food Facts o no tiene código) como borrador:
     * la ubicación se propone por el nombre y la caducidad por la categoría. Después sigue el flujo
     * normal de confirmación (unidades, ubicación, fecha leída del envase).
     */
    fun borradorManual(datos: DatosAlimento, codigo: String = "") {
        val nombre = limpiarNombre(datos.nombre)
        if (nombre.isEmpty()) return
        val h = hoy()
        val base = Alimento(
            id = nuevoId(),
            nombre = nombre,
            codigoBarras = codigo,
            categoria = datos.categoria,
            fechaCaducidad = h.plus(DatePeriod(days = datos.categoria.diasVidaUtil)),
            fechaRegistro = h,
            cantidad = textoUnidades(datos.unidades.coerceIn(1, 99)),
            ubicacion = sugerirUbicacion(nombre, datos.categoria),
        )
        borrador.value = Borrador.Listo(conUbicacionAprendida(base))
    }

    /** Aplica la ubicación que el usuario eligió otras veces para este producto, si la hay. */
    private fun conUbicacionAprendida(alimento: Alimento): Alimento {
        val aprendida = ajustes.observarUbicaciones().value[claveUbicacion(alimento.nombre)] ?: return alimento
        if (aprendida == alimento.ubicacion) return alimento
        val dias = aprendida.diasVidaUtil(alimento.categoria)
        return alimento.copy(ubicacion = aprendida, fechaCaducidad = hoy().plus(DatePeriod(days = dias)))
    }

    /** Recuerda las ubicaciones que el usuario cambió respecto a la sugerida (o a la aprendida). */
    private suspend fun recordarCambiosDeUbicacion(alimentos: List<Alimento>) {
        val aprendidas = ajustes.observarUbicaciones().value
        for (a in alimentos) {
            val clave = claveUbicacion(a.nombre)
            val sugerida = aprendidas[clave] ?: sugerirUbicacion(a.nombre, a.categoria)
            if (a.ubicacion != sugerida) recordarUbicacion(a.nombre, a.ubicacion)
        }
    }

    /** Guardar la preferencia es secundario: si falla (sin conexión) no se interrumpe lo que se estaba haciendo. */
    private suspend fun recordarUbicacion(nombre: String, ubicacion: Ubicacion) {
        try {
            ajustes.recordarUbicacion(claveUbicacion(nombre), ubicacion)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // se volverá a sugerir la ubicación por defecto
        }
    }

    /** Fija el presupuesto mensual de compra; un importe nulo o no positivo lo quita. */
    fun guardarPresupuesto(euros: Double?) {
        val valor = euros?.takeIf { it > 0.0 }
        guardando {
            ajustes.guardarPresupuesto(valor)
            mensaje.value = if (valor == null) "Presupuesto quitado" else "Presupuesto guardado"
        }
    }

    /** Plan de comidas de la semana (día 1–7 → receta). */
    val plan: StateFlow<Map<Int, String>> get() = ajustes.observarPlan()

    /** Pone [receta] en el [dia] del plan; null deja el día libre. */
    fun planificar(dia: Int, receta: String?) {
        if (dia !in 1..7) return
        guardando {
            val actual = ajustes.observarPlan().value
            ajustes.guardarPlan(if (receta == null) actual - dia else actual + (dia to receta))
        }
    }

    /** Añade a la compra lo que falta para todas las recetas del plan. */
    fun anadirFaltantesDelPlan() {
        val recetas = CATALOGO_RECETAS + ajustes.observarRecetasPropias().value.map { it.aReceta() }
        val estado = uiState.value
        val faltan = faltantesDelPlan(ajustes.observarPlan().value, recetas, estado.alimentos, estado.hoy)
        if (faltan.isEmpty()) mensaje.value = "No te falta nada para el plan" else anadirFaltantesACompra(faltan, "el plan semanal")
    }

    /** Recetas escritas por el usuario. */
    val recetasPropias: StateFlow<List<RecetaPropia>> get() = ajustes.observarRecetasPropias()

    /** Guarda una receta propia; si ya hay otra con ese nombre (o es del catálogo) no se guarda. */
    fun guardarRecetaPropia(receta: RecetaPropia) {
        val actuales = ajustes.observarRecetasPropias().value
        val repetida = CATALOGO_RECETAS.any { it.nombre.equals(receta.nombre, ignoreCase = true) } ||
            actuales.any { it.nombre.equals(receta.nombre, ignoreCase = true) }
        when {
            repetida -> mensaje.error("Ya hay una receta con ese nombre")
            actuales.size >= MAX_RECETAS_PROPIAS -> mensaje.error("Has llegado al máximo de recetas propias")
            else -> guardando {
                ajustes.guardarRecetasPropias(actuales + receta)
                mensaje.value = "Receta guardada"
            }
        }
    }

    fun eliminarRecetaPropia(nombre: String) {
        guardando {
            ajustes.guardarRecetasPropias(ajustes.observarRecetasPropias().value.filterNot { it.nombre == nombre })
            val favoritas = ajustes.observarRecetasFavoritas().value
            if (nombre in favoritas) ajustes.guardarRecetasFavoritas(favoritas - nombre)
            mensaje.value = "Receta eliminada"
        }
    }

    /** Cuándo avisar de lo que caduca. */
    val avisos: StateFlow<ConfigAvisos> get() = ajustes.observarAvisos()

    fun guardarAvisos(config: ConfigAvisos) {
        guardando {
            ajustes.guardarAvisos(config)
            mensaje.value = if (config.activos) "Avisos guardados" else "Avisos desactivados"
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
                val resto = textoUnidades(total - quitar)
                repositorio.actualizar(alimento.copy(cantidad = resto))
                val retiradaId = registrarRetirada(alimento, quitar, consumida = reponer)
                deshacerPendiente.value = Deshacer(alimento, parcial = true, restoTrasConsumir = resto, retiradaId = retiradaId, itemCompraId = null)
                mensaje.value = if (reponer) "Consumido: quedan ${total - quitar}" else "Retirado: quedan ${total - quitar}"
                return@guardando
            }
            repositorio.eliminar(id)
            val retiradaId = registrarRetirada(alimento, total, consumida = reponer)
            var itemCompraId: String? = null
            if (reponer && compras.observar().first().none { claveUbicacion(it.nombre) == claveUbicacion(alimento.nombre) }) {
                val item = ItemCompra(id = nuevoId(), nombre = alimento.nombre, nota = "Marcado como consumido")
                compras.anadir(item)
                itemCompraId = item.id
            }
            deshacerPendiente.value = Deshacer(alimento, parcial = false, restoTrasConsumir = null, retiradaId = retiradaId, itemCompraId = itemCompraId)
            mensaje.value = if (reponer) "Consumido. Lo añadimos a la compra" else "Producto retirado"
        }
    }

    /**
     * Deshace el último consumo o retirada: devuelve el alimento (o las unidades), quita el apunte de
     * desperdicio y quita de la compra lo que ese consumo había añadido. Solo vale para lo último.
     */
    fun deshacer() {
        val d = deshacerPendiente.value ?: return
        guardando(limpiarDeshacer = false) {
            val actual = repositorio.obtenerPorId(d.original.id)
            if (d.parcial && actual != null) {
                if (actual.cantidad != d.restoTrasConsumir) {
                    deshacerPendiente.value = null
                    mensaje.error("Ya no se puede deshacer: el producto ha cambiado")
                    return@guardando
                }
                repositorio.actualizar(actual.copy(cantidad = d.original.cantidad))
            } else if (actual == null) {
                repositorio.anadir(d.original)
            }
            deshacerPendiente.value = null
            // Lo secundario (estadísticas y compra) no debe dejar el alimento sin devolver
            val fallo = runCatching {
                d.retiradaId?.let { retiradas.eliminar(it) }
                d.itemCompraId?.let { compras.eliminar(it) }
            }.exceptionOrNull()
            if (fallo is CancellationException) throw fallo
            if (fallo != null) {
                mensaje.error("Devuelto, pero no se pudo limpiar el registro de desperdicio")
            } else {
                mensaje.value = "${d.original.nombre} vuelve a la nevera"
            }
        }
    }

    /**
     * Cierra la compra: lo marcado se quita de la lista y, de ello, los artículos de [aNevera] pasan al
     * inventario con categoría, ubicación y caducidad propuestas. Los alimentos se guardan primero:
     * si falla, la lista queda intacta y se puede reintentar sin duplicar nada.
     */
    fun terminarCompra(aNevera: Set<String>) {
        guardando {
            val marcados = compras.observar().first().filter { it.marcado }
            if (marcados.isEmpty()) return@guardando
            val nuevos = marcados
                .filter { it.id in aNevera }
                .map { conUbicacionAprendida(alimentoDeCompra(it.nombre, hoy(), it.cantidad)) }
            val guardados = mutableListOf<Alimento>()
            try {
                nuevos.forEach { repositorio.anadir(it); guardados += it }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                guardados.forEach { runCatching { repositorio.eliminar(it.id) } }
                throw e
            }
            marcados.forEach { compras.eliminar(it.id) }
            mensaje.value = when {
                nuevos.isEmpty() -> "Compra terminada"
                nuevos.size == 1 -> "${nuevos.first().nombre} pasa a la nevera"
                else -> "${nuevos.size} productos pasan a la nevera"
            }
        }
    }

    /** Apunta en la lista de la compra algo escrito a mano ("sal", "papel de cocina"). */
    fun anadirACompra(texto: String) {
        val nombre = texto.trim().replace(Regex("\\s+"), " ").take(60)
        if (nombre.isEmpty()) return
        guardando {
            if (compras.observar().first().any { claveUbicacion(it.nombre) == claveUbicacion(nombre) }) {
                mensaje.value = "$nombre ya está en la lista"
            } else {
                compras.anadir(ItemCompra(id = nuevoId(), nombre = nombre, nota = "Añadido a mano"))
                mensaje.value = "$nombre añadido a la compra"
            }
        }
    }

    /** Marca o desmarca una receta como favorita. */
    fun alternarRecetaFavorita(nombre: String) {
        guardando {
            val actuales = ajustes.observarRecetasFavoritas().value
            ajustes.guardarRecetasFavoritas(if (nombre in actuales) actuales - nombre else actuales + nombre)
        }
    }

    /**
     * Anota que se ha cocinado una receta: gasta una unidad de cada alimento usado (si solo queda una,
     * se retira) y lo apunta como consumido en el registro de desperdicio. No toca la lista de la compra.
     */
    fun cocinarReceta(idsAlimentos: List<String>, receta: String) {
        guardando {
            val gastados = mutableListOf<String>()
            for (id in idsAlimentos.distinct()) {
                val alimento = repositorio.obtenerPorId(id) ?: continue
                val total = alimento.unidades()
                if (total > 1) {
                    repositorio.actualizar(alimento.copy(cantidad = textoUnidades(total - 1)))
                } else {
                    repositorio.eliminar(id)
                }
                registrarRetirada(alimento, 1, consumida = true)
                gastados += alimento.nombre
            }
            mensaje.value = if (gastados.isEmpty()) "No quedaba nada de lo que usa $receta" else "Anotado: has cocinado $receta"
        }
    }

    /** Marca o desmarca un producto como "siempre en casa": cuando falte, se sugiere en la compra. */
    fun alternarBasico(nombre: String) {
        val limpio = limpiarNombre(nombre)
        if (limpio.isEmpty()) return
        guardando {
            val actuales = ajustes.observarBasicos().value
            val clave = claveUbicacion(limpio)
            val nuevos = if (actuales.any { claveUbicacion(it) == clave }) {
                actuales.filterNot { claveUbicacion(it) == clave }
            } else {
                actuales + limpio
            }
            ajustes.guardarBasicos(nuevos)
            mensaje.value = if (nuevos.size > actuales.size) "$limpio será un básico de casa" else "$limpio ya no es un básico"
        }
    }

    /** Añade a la lista de la compra un producto sugerido por frecuencia. */
    fun anadirSugerencia(nombre: String) {
        guardando {
            if (compras.observar().first().none { claveUbicacion(it.nombre) == claveUbicacion(nombre) }) {
                val esBasico = ajustes.observarBasicos().value.any { claveUbicacion(it) == claveUbicacion(nombre) }
                compras.anadir(
                    ItemCompra(id = nuevoId(), nombre = nombre, nota = if (esBasico) "Básico de casa" else "Lo consumes a menudo"),
                )
            }
        }
    }

    /** Cambia cuántas unidades hay que comprar de un artículo de la lista (1 a 99). */
    fun cambiarCantidadCompra(id: String, cantidad: Int) {
        guardando { compras.actualizarCantidad(id, cantidad.coerceIn(1, 99)) }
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
    /** Repite lo último que falló (guardar un cambio o cargar los datos). */
    fun reintentar() {
        val repetir = reintento.value ?: return
        reintento.value = null
        repetir()
    }

    fun mensajeMostrado() {
        mensaje.value = null
        reintento.value = null
        // Pasado el aviso ya no se ofrece deshacer
        deshacerPendiente.value = null
    }

    /** Ejecuta una operación de escritura y avisa al usuario si no se pudo guardar. */
    private fun guardando(limpiarDeshacer: Boolean = true, operacion: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                // Cualquier otra escritura invalida el "deshacer": solo se deshace lo último
                escritura.withLock {
                    if (limpiarDeshacer) deshacerPendiente.value = null
                    reintento.value = null
                    operacion()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reintento.value = { guardando(limpiarDeshacer, operacion) }
                mensaje.error("No se pudo guardar el cambio. Revisa tu conexión")
            }
        }
    }

    /**
     * Apunta lo consumido o tirado para las estadísticas de desperdicio. Es información secundaria:
     * si no se puede guardar, retirar el alimento sigue contando como hecho.
     */
    private suspend fun registrarRetirada(alimento: Alimento, unidades: Int, consumida: Boolean): String? {
        try {
            val id = nuevoId()
            retiradas.anadir(
                Retirada(
                    id = id,
                    fecha = hoy(),
                    nombre = alimento.nombre,
                    categoria = alimento.categoria,
                    unidades = unidades.coerceAtLeast(1),
                    consumida = consumida,
                ),
            )
            return id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // sin conexión o tabla no disponible: no se bloquea el consumo
            return null
        }
    }

    /** Aviso si el gasto del mes se acerca al presupuesto o lo supera; null si no hay presupuesto o va bien. */
    private suspend fun avisoPresupuesto(): String? {
        val presupuesto = ajustes.observarPresupuesto().first() ?: return null
        val h = hoy()
        val gastado = gastos.observar().first().resumenDe(h.year, h.month.ordinal + 1).total
        return when (estadoPresupuesto(gastado, presupuesto)) {
            EstadoPresupuesto.SUPERADO ->
                "Has superado el presupuesto del mes: ${formatearEuros(gastado)} de ${formatearEuros(presupuesto)}"
            EstadoPresupuesto.CERCA ->
                "Llevas ${formatearEuros(gastado)} de ${formatearEuros(presupuesto)} del presupuesto"
            EstadoPresupuesto.DENTRO -> null
        }
    }

    private suspend fun incorporar(alimentos: List<Alimento>): List<Alimento> {
        // Cada alimento recibe un id propio para poder añadir el mismo producto varias veces.
        val nuevos = alimentos.map { it.copy(id = nuevoId()) }
        val guardados = mutableListOf<Alimento>()
        try {
            nuevos.forEach { repositorio.anadir(it); guardados += it }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            // A medias: se retira lo que ya entró para que reintentar no lo duplique.
            guardados.forEach { runCatching { repositorio.eliminar(it.id) } }
            throw e
        }

        // Lo que acabamos de comprar deja de estar "agotado" (se compara por palabras: "Empanada" no es "Pan").
        // Se compara el núcleo (primera palabra): "Chocolate con leche" no es "Leche".
        val nucleosNuevos = nuevos.mapNotNull { nucleo(it.nombre) }
        compras.observar().first()
            .filter { item ->
                val n = nucleo(item.nombre)
                n != null && nucleosNuevos.any { mismoNucleo(n, it) }
            }
            .forEach { compras.eliminar(it.id) }

        mensaje.value = if (nuevos.size == 1) {
            "${nuevos.first().nombre} añadido"
        } else {
            "${nuevos.size} productos añadidos"
        }
        return nuevos
    }

    private fun nucleo(nombre: String): String? =
        claveUbicacion(nombre).split(' ').firstOrNull { it.isNotEmpty() }

    private fun mismoNucleo(a: String, b: String): Boolean =
        a == b || a == b + "S" || b == a + "S" || a == b + "ES" || b == a + "ES"

    /** Aviso para el usuario: un [error] cambia su aspecto y se queda más tiempo en pantalla. */
    private class Avisos(inicial: String?) {
        val flow = MutableStateFlow(inicial?.let { Aviso(it, false) })
        var value: String?
            get() = flow.value?.texto
            set(v) { flow.value = v?.let { Aviso(it, false) } }
        fun error(texto: String) { flow.value = Aviso(texto, true) }
    }

    private data class Aviso(val texto: String, val error: Boolean)

    private data class EstadoAvisos(val cargando: Boolean, val aviso: Aviso?, val deshacer: Deshacer?, val reintento: Boolean)

    /** Foto de lo último que se consumió o tiró, para poder volver atrás. */
    private class Deshacer(
        val original: Alimento,
        val parcial: Boolean,
        /** Cantidad que quedó tras un consumo parcial; si ha cambiado, ya no se puede deshacer. */
        val restoTrasConsumir: String?,
        val retiradaId: String?,
        /** Artículo que este consumo añadió a la compra (null si ya estaba o no se añadió). */
        val itemCompraId: String?,
    )

    private fun mensajeDeError(e: Exception): String = when (e) {
        is ProductoNoEncontradoException -> "No encontramos el producto ${e.codigo}"
        is IllegalArgumentException -> "Código de barras no válido"
        else -> "No se pudo consultar el producto. Revisa tu conexión"
    }
}

/** Las partes del estado que se combinan aparte (un `combine` admite como máximo 5 flujos). */
private data class EstadoExtra(
    val borrador: Borrador,
    val ticket: EstadoTicket,
    val gastos: Pair<List<Gasto>, List<LineaCompra>>,
    val retiradas: Triple<List<Retirada>, List<String>, List<String>>,
    val presupuesto: Double?,
)
