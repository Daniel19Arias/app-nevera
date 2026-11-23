package com.example.appnevera.ui

import com.example.appnevera.domain.resumenCaducidad
import kotlinx.datetime.LocalDate
import com.example.appnevera.domain.export.exportarDatosJson
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.appnevera.data.CompraRepositoryEnMemoria
import com.example.appnevera.data.GastoRepositoryEnMemoria
import com.example.appnevera.data.supabase.GastoRepositorySupabase
import com.example.appnevera.data.InventarioRepositoryEnMemoria
import com.example.appnevera.data.remote.OpenFoodFactsApi
import com.example.appnevera.data.supabase.AjustesRepositorySupabase
import com.example.appnevera.data.supabase.AlmacenSesion
import com.example.appnevera.data.supabase.RetiradaRepositorySupabase
import com.example.appnevera.data.supabase.AlmacenSesionEnMemoria
import com.example.appnevera.data.supabase.AuthSupabase
import com.example.appnevera.data.supabase.CompraRepositorySupabase
import com.example.appnevera.data.supabase.InventarioRepositorySupabase
import com.example.appnevera.data.supabase.SupabaseConfig
import com.example.appnevera.data.supabase.crearSupabaseClient
import com.example.appnevera.domain.model.fechaDeHoy
import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.presentation.InventarioViewModel
import com.example.appnevera.presentation.alimentosDemo
import com.example.appnevera.presentation.compraDemo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Pantalla { INICIO, INVENTARIO, RECETAS, INFORME, AJUSTES, ESCANER }

/**
 * Punto de entrada de la UI compartida. Lo llaman MainActivity (Android) y el ViewController (iOS).
 *
 * @param config conexión a Supabase. Si es null la app funciona en modo demostración,
 * con datos de ejemplo que no se guardan.
 * @param alIniciarSesion se ejecuta cada vez que hay un usuario con sesión; recibe una función
 * que da su token de acceso vigente (p. ej. para registrar el token de notificaciones).
 */
@Composable
fun App(
    config: SupabaseConfig? = null,
    almacenSesion: AlmacenSesion? = null,
    alIniciarSesion: (suspend (tokenSesion: suspend () -> String?) -> Unit)? = null,
    /** Se ejecuta justo antes de cerrar sesión, con el token de acceso aún válido (para dar de baja el dispositivo). */
    alCerrarSesion: (suspend (tokenSesion: String?) -> Unit)? = null,
    /** Se ejecuta cada vez que cambian los alimentos (p. ej. para actualizar el widget de la pantalla de inicio). */
    alCambiarResumen: ((resumen: String) -> Unit)? = null,
    preferencias: AlmacenPreferencias? = null,
) {
    val prefs = remember(preferencias) { Preferencias(preferencias ?: AlmacenPreferenciasEnMemoria()) }
    val oscuro = when (prefs.modoTema) {
        ModoTema.SISTEMA -> isSystemInDarkTheme()
        ModoTema.CLARO -> false
        ModoTema.OSCURO -> true
    }
    NeveraTheme(oscuro = oscuro) {
        if (config == null) {
            val viewModel = viewModel {
                InventarioViewModel(
                    repositorio = InventarioRepositoryEnMemoria(alimentosDemo(fechaDeHoy())),
                    remoto = OpenFoodFactsApi(),
                    compras = CompraRepositoryEnMemoria(compraDemo()),
                    mensajeInicial = "Modo demostración: configura Supabase para guardar tus datos",
                )
            }
            NeveraApp(viewModel, prefs, email = null, onCerrarSesion = null)
            return@NeveraTheme
        }

        val auth = remember(config) { AuthSupabase(config, almacenSesion ?: AlmacenSesionEnMemoria()) }
        val sesion by auth.sesion.collectAsState()
        val usuario = sesion
        val scope = rememberCoroutineScope()

        if (usuario == null) {
            LoginScreen(onEntrar = auth::iniciarSesion)
        } else {
            LaunchedEffect(usuario.email) { alIniciarSesion?.invoke(auth::tokenActual) }
            // Un ViewModel por usuario: al cerrar sesión no queda ningún dato en memoria.
            val viewModel = viewModel(key = usuario.email) {
                val cliente = crearSupabaseClient(config, token = auth::tokenActual)
                InventarioViewModel(
                    repositorio = InventarioRepositorySupabase(cliente),
                    remoto = OpenFoodFactsApi(),
                    compras = CompraRepositorySupabase(cliente),
                    gastos = GastoRepositorySupabase(cliente),
                    retiradas = RetiradaRepositorySupabase(cliente),
                    ajustes = AjustesRepositorySupabase(cliente),
                )
            }
            NeveraApp(viewModel, prefs, email = usuario.email, alCambiarResumen = alCambiarResumen, onCerrarSesion = {
                scope.launch {
                    runCatching { alCerrarSesion?.invoke(auth.tokenActual()) }
                    auth.cerrarSesion()
                }
            })
        }
    }
}

@Composable
private fun NeveraApp(
    viewModel: InventarioViewModel,
    prefs: Preferencias,
    email: String?,
    onCerrarSesion: (() -> Unit)?,
    alCambiarResumen: ((String) -> Unit)? = null,
) {
    val c = Nevera.colores
    val estado by viewModel.uiState.collectAsState()
    if (alCambiarResumen != null) {
        LaunchedEffect(estado.alimentos, estado.hoy) { alCambiarResumen(resumenCaducidad(estado.alimentos, estado.hoy)) }
    }
    val compartir = rememberCompartirTexto()
    var pantalla by remember { mutableStateOf(Pantalla.INICIO) }
    // Alimento del inventario cuya fecha de caducidad se está volviendo a leer con la cámara
    var alimentoFecha by remember { mutableStateOf<Alimento?>(null) }
    var modoSuper by remember { mutableStateOf(false) }

    // Atrás cierra lo que esté encima (modo súper, lectura de fecha, escáner) y luego vuelve al Inicio
    ManejarAtras(activo = modoSuper || alimentoFecha != null || pantalla != Pantalla.INICIO) {
        when {
            modoSuper -> modoSuper = false
            alimentoFecha != null -> alimentoFecha = null
            pantalla == Pantalla.ESCANER -> {
                viewModel.descartarBorrador()
                viewModel.descartarTicket()
                pantalla = Pantalla.INICIO
            }
            else -> pantalla = Pantalla.INICIO
        }
    }

    Surface(color = c.bg, contentColor = c.ink, modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // En horizontal (móvil girado o tablet) la barra pasa a un lateral para no quitar altura útil
            val horizontal = maxWidth > maxHeight && maxWidth >= 560.dp
            ContenedorAdaptable(
                horizontal = horizontal,
                barra = {
                    BarraNavegacion(
                        lateral = horizontal,
                        inicioActivo = pantalla == Pantalla.INICIO || pantalla == Pantalla.ESCANER,
                        inventarioActivo = pantalla == Pantalla.INVENTARIO,
                        recetasActivo = pantalla == Pantalla.RECETAS,
                        informeActivo = pantalla == Pantalla.INFORME,
                        onInicio = { pantalla = Pantalla.INICIO },
                        onInventario = { pantalla = Pantalla.INVENTARIO },
                        onRecetas = { pantalla = Pantalla.RECETAS },
                        onInforme = { pantalla = Pantalla.INFORME },
                    )
                },
            ) { areaContenido ->
                Box(areaContenido.statusBarsPadding()) {
                    if (estado.cargando) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                            color = c.brand,
                            trackColor = c.soft,
                        )
                    }
                    when (pantalla) {
                        Pantalla.INVENTARIO -> InventarioScreen(
                            estado = estado,
                            onConsumir = viewModel::consumir,
                            onLeerFecha = { alimentoFecha = it },
                            onMover = { alimento, ubicacion -> viewModel.moverA(alimento.id, ubicacion) },
                            onAbrir = { alimento -> viewModel.marcarAbierto(alimento.id) },
                            onConfirmarFecha = { alimento -> viewModel.confirmarFecha(alimento.id) },
                            onEditar = { alimento, datos -> viewModel.editarAlimento(alimento.id, datos) },
                            onBasico = { alimento -> viewModel.alternarBasico(alimento.nombre) },
                            onAnadirSobras = viewModel::anadirSobras,
                            onEscanear = { pantalla = Pantalla.ESCANER },
                        )
                        Pantalla.AJUSTES -> AjustesScreen(
                            preferencias = prefs,
                            presupuesto = estado.presupuesto,
                            onGuardarPresupuesto = viewModel::guardarPresupuesto,
                            avisos = viewModel.avisos.collectAsState().value,
                            onGuardarAvisos = viewModel::guardarAvisos,
                            onExportar = { compartir("Datos de Frescor", exportarDatosJson(estado)) },
                            email = email,
                            onCerrarSesion = onCerrarSesion,
                        )
                        Pantalla.RECETAS -> RecetasScreen(
                            estado = estado,
                            onFavorita = viewModel::alternarRecetaFavorita,
                            propias = viewModel.recetasPropias.collectAsState().value,
                            onGuardarPropia = viewModel::guardarRecetaPropia,
                            onEliminarPropia = viewModel::eliminarRecetaPropia,
                            plan = viewModel.plan.collectAsState().value,
                            onPlanificar = viewModel::planificar,
                            onAnadirPlan = viewModel::anadirFaltantesDelPlan,
                            onCocinar = { sug -> viewModel.cocinarReceta(sug.usa.map { it.id }, sug.receta.nombre) },
                            onAnadirFaltan = { sug ->
                                viewModel.anadirFaltantesACompra(sug.faltan.map { it.texto }, sug.receta.nombre)
                            },
                        )
                        Pantalla.INFORME -> InformeScreen(
                            gastos = estado.gastos,
                            hoy = estado.hoy,
                            onEliminar = viewModel::eliminarGasto,
                            retiradas = estado.retiradas,
                            presupuesto = estado.presupuesto,
                            lineasCompra = estado.lineasCompra,
                            onGuardarPresupuesto = viewModel::guardarPresupuesto,
                        )
                        Pantalla.INICIO, Pantalla.ESCANER -> DashboardScreen(
                            estado = estado,
                            onVerTodo = { pantalla = Pantalla.INVENTARIO },
                            onAlternarCompra = viewModel::alternarCompra,
                            onQuitarCompra = viewModel::quitarDeCompra,
                            onCantidadCompra = viewModel::cambiarCantidadCompra,
                            onVaciarComprados = viewModel::vaciarComprados,
                            onModoSuper = { modoSuper = true },
                            nombreHogar = prefs.nombreHogar,
                            onAjustes = { pantalla = Pantalla.AJUSTES },
                            onEscanear = { pantalla = Pantalla.ESCANER },
                            onAnadirSugerencia = viewModel::anadirSugerencia,
                            onAnadirManual = viewModel::anadirACompra,
                        )
                    }
                    // Dentro del área de contenido: queda siempre encima de la barra, crezca lo que crezca el texto
                    BotonEscanear(
                        onClick = { pantalla = Pantalla.ESCANER },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                    )
                }
            }

            if (pantalla == Pantalla.ESCANER) {
                EscanerScreen(
                    borrador = estado.borrador,
                    ticket = estado.ticket,
                    hoy = estado.hoy,
                    onCerrar = {
                        viewModel.descartarBorrador()
                        viewModel.descartarTicket()
                        pantalla = Pantalla.INICIO
                    },
                    onCodigoDetectado = viewModel::escanearCodigo,
                    onAltaManual = viewModel::borradorManual,
                    onAnadirBorrador = { cantidad, dias, ubicacion, seguirEscaneando, fechaLeida ->
                        viewModel.confirmarBorrador(cantidad, dias, ubicacion, fechaLeida)
                        // Con "Seguir escaneando" el escáner se queda abierto para el siguiente producto
                        if (!seguirEscaneando) pantalla = Pantalla.INVENTARIO
                    },
                    onTicketLeyendo = viewModel::ticketLeyendo,
                    onTicketLeido = viewModel::procesarTicket,
                    onDescartarTicket = viewModel::descartarTicket,
                    onAnadirTicket = { alimentos, totalGastado, lineas ->
                        viewModel.anadirAlimentos(alimentos, totalGastado, lineas)
                        pantalla = Pantalla.INVENTARIO
                    },
                    onGuardarSoloGasto = { total ->
                        viewModel.anadirSoloGasto(total)
                        pantalla = Pantalla.INFORME
                    },
                )
            }

            if (modoSuper) {
                ModoSuperScreen(
                    compra = estado.compra,
                    onAlternar = viewModel::alternarCompra,
                    onTerminar = { aNevera ->
                        viewModel.terminarCompra(aNevera)
                        modoSuper = false
                    },
                    onCerrar = { modoSuper = false },
                )
            }

            alimentoFecha?.let { alimento ->
                EscanerFechaScreen(
                    alimento = alimento,
                    hoy = estado.hoy,
                    onGuardar = { fecha ->
                        viewModel.actualizarFecha(alimento.id, fecha)
                        alimentoFecha = null
                    },
                    onCerrar = { alimentoFecha = null },
                )
            }

            AvisoSuperior(
                mensaje = estado.mensaje,
                esError = estado.mensajeEsError,
                accion = when {
                    estado.deshacerDisponible -> "Deshacer" to viewModel::deshacer
                    estado.mensajeEsError && estado.reintentarDisponible -> "Reintentar" to viewModel::reintentar
                    else -> null
                },
                onOcultar = viewModel::mensajeMostrado,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}

@Composable
private fun BarraNavegacion(
    lateral: Boolean,
    inicioActivo: Boolean,
    inventarioActivo: Boolean,
    recetasActivo: Boolean,
    informeActivo: Boolean,
    onInicio: () -> Unit,
    onInventario: () -> Unit,
    onRecetas: () -> Unit,
    onInforme: () -> Unit,
) {
    val c = Nevera.colores
    // Cuatro pestañas en una fila no admiten letra muy grande: se limita al 130 % para que no se corten
    val d = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides
            androidx.compose.ui.unit.Density(d.density, d.fontScale.coerceAtMost(1.3f)),
    ) {
    val items: @Composable (Modifier) -> Unit = { m ->
        ItemNavegacion("Inicio", inicioActivo, onInicio, m) { color ->
            Icon(Icons.Filled.Home, null, tint = color, modifier = Modifier.size(22.dp))
        }
        ItemNavegacion("Inventario", inventarioActivo, onInventario, m) { color ->
            IconoDibujado(Icono.NEVERA, color, tamano = 22.dp)
        }
        ItemNavegacion("Recetas", recetasActivo, onRecetas, m) { color ->
            IconoDibujado(Icono.OLLA, color, tamano = 22.dp)
        }
        ItemNavegacion("Informe", informeActivo, onInforme, m) { color ->
            Text("€", color = color, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
    if (lateral) {
        Row(Modifier.fillMaxHeight().background(c.surface)) {
            Column(
                modifier = Modifier
                    .width(88.dp)
                    .fillMaxHeight()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceEvenly,
            ) { items(Modifier.fillMaxWidth()) }
            Box(Modifier.width(1.dp).fillMaxHeight().background(c.line))
        }
    } else {
        Column(Modifier.fillMaxWidth().background(c.surface)) {
            HorizontalDivider(color = c.line)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) { items(Modifier.weight(1f)) }
        }
    }
    }
}

/** Contenido más barra: abajo en vertical, a la izquierda en horizontal. */
@Composable
private fun ContenedorAdaptable(
    horizontal: Boolean,
    barra: @Composable () -> Unit,
    contenido: @Composable (Modifier) -> Unit,
) {
    if (horizontal) {
        Row(Modifier.fillMaxSize()) {
            barra()
            contenido(Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            contenido(Modifier.weight(1f).fillMaxWidth())
            barra()
        }
    }
}

@Composable
private fun ItemNavegacion(
    texto: String,
    activo: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icono: @Composable (Color) -> Unit,
) {
    val c = Nevera.colores
    val color = if (activo) c.brand else c.muted
    Column(
        modifier = modifier
            .semantics(mergeDescendants = true) {
                contentDescription = texto
                role = androidx.compose.ui.semantics.Role.Tab
                selected = activo
            }
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .widthIn(min = 56.dp)
                .heightIn(min = 32.dp)
                .clip(CircleShape)
                .background(if (activo) c.soft else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            icono(color)
        }
        Text(
            texto,
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun BotonEscanear(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Nevera.colores
    Row(
        modifier = modifier
            .heightIn(min = 56.dp)
            .shadow(10.dp, CircleShape, ambientColor = c.brand, spotColor = c.brand)
            .clip(CircleShape)
            .background(c.brand)
            .clickable(onClick = onClick, role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Escanear alimento")
            .padding(start = 20.dp, end = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconoDibujado(Icono.ESCANER, c.brandInk)
        Spacer(Modifier.width(10.dp))
        Text("Escanear alimento", color = c.brandInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
    }
}

/** Aviso oscuro en la parte superior, como el "toast" del prototipo. */
@Composable
private fun AvisoSuperior(
    mensaje: String?,
    esError: Boolean,
    accion: Pair<String, () -> Unit>?,
    onOcultar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Nevera.colores
    var ultimo by remember { mutableStateOf("") }
    if (mensaje != null) ultimo = mensaje
    // El aspecto de error se recuerda mientras dura el fundido de salida
    var ultimoEsError by remember { mutableStateOf(false) }
    if (mensaje != null) ultimoEsError = esError

    LaunchedEffect(mensaje) {
        if (mensaje != null) {
            delay(if (esError) 5_500 else if (accion != null) 6_000 else 2_600)
            onOcultar()
        }
    }

    AnimatedVisibility(
        visible = mensaje != null,
        modifier = modifier,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Row(
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .fillMaxWidth()
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                .background(c.ink)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier.size(20.dp).clip(CircleShape).background(if (ultimoEsError) c.danger else c.mint),
                contentAlignment = Alignment.Center,
            ) {
                if (ultimoEsError) {
                    Icon(Icons.Filled.Close, null, tint = Color.White, modifier = Modifier.size(13.dp))
                } else {
                    Icon(Icons.Filled.Check, null, tint = Color(0xFF10281C), modifier = Modifier.size(13.dp))
                }
            }
            Text(ultimo, color = c.bg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (accion != null) {
                Text(
                    text = accion.first,
                    color = c.mint,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = accion.second)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}
