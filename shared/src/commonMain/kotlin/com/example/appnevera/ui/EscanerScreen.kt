package com.example.appnevera.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.appnevera.domain.gastos.formatearEuros
import com.example.appnevera.domain.model.Alimento
import com.example.appnevera.domain.model.Categoria
import com.example.appnevera.domain.model.DatosAlimento
import com.example.appnevera.domain.model.unidades
import com.example.appnevera.domain.model.LineaCompra
import com.example.appnevera.domain.model.Ubicacion
import com.example.appnevera.domain.model.diasRestantes
import com.example.appnevera.presentation.Borrador
import com.example.appnevera.presentation.EstadoTicket
import kotlin.math.max
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import com.example.appnevera.domain.caducidad.ParserFechaCaducidad
import com.example.appnevera.domain.ticket.EdicionLinea
import com.example.appnevera.domain.ticket.ParserTicket
import com.example.appnevera.domain.ticket.comoEdicion
import com.example.appnevera.domain.ticket.editada
import kotlinx.datetime.plus

/** Fotogramas seguidos con el mismo resultado antes de hacer la foto del ticket automáticamente. */
private const val FOTOGRAMAS_ESTABLES_TICKET = 3

private enum class ModoEscaner { BARRAS, TICKET }
private enum class FaseEscaner { BUSCANDO, DETECTADO }

internal val FONDO_CAMARA = Color(0xFF0A130F)

/**
 * Escáner con la cámara real. En modo código de barras lee EAN/UPC y resuelve el producto
 * contra Open Food Facts. El modo ticket lee el texto con OCR, propone los productos con su
 * fecha de caducidad y el total, y deja corregirlos antes de añadirlos.
 */
@Composable
fun EscanerScreen(
    borrador: Borrador,
    ticket: EstadoTicket,
    hoy: LocalDate,
    onCerrar: () -> Unit,
    onCodigoDetectado: (String) -> Unit,
    onAltaManual: (DatosAlimento, codigo: String) -> Unit,
    onAnadirBorrador: (cantidad: Int, dias: Int, ubicacion: Ubicacion, seguirEscaneando: Boolean, fechaLeida: Boolean) -> Unit,
    onTicketLeyendo: () -> Unit,
    onTicketLeido: (List<String>?) -> Unit,
    onDescartarTicket: () -> Unit,
    onAnadirTicket: (List<Alimento>, Double?, List<LineaCompra>) -> Unit,
    onGuardarSoloGasto: (Double) -> Unit,
) {
    val c = Nevera.colores
    var modo by remember { mutableStateOf(ModoEscaner.BARRAS) }
    var fase by remember { mutableStateOf(FaseEscaner.BUSCANDO) }
    var intento by remember { mutableIntStateOf(0) }
    var solicitudCaptura by remember { mutableIntStateOf(0) }
    var codigoLeido by remember { mutableStateOf<String?>(null) }
    var linterna by remember { mutableStateOf(false) }
    var dialogoManual by remember { mutableStateOf(false) }
    // Alta a mano: null = cerrado; si no, el código que se leyó ("" si no tiene)
    var altaManual by remember { mutableStateOf<String?>(null) }
    // Escaneo seguido: tras añadir un producto el escáner sigue abierto para el siguiente
    var seguirEscaneando by remember { mutableStateOf(false) }
    var anadidosSesion by remember { mutableIntStateOf(0) }
    // Último código añadido: la cámara sigue apuntándole un momento y no debe volver a leerse
    var ultimoAnadido by remember { mutableStateOf<String?>(null) }
    var apuntandoFecha by remember { mutableStateOf(false) }
    // Ticket: línea cuya fecha se está escaneando, fechas leídas y líneas desmarcadas/marcadas por el usuario
    var lineaFecha by remember { mutableStateOf<Int?>(null) }
    val fechasTicket = remember { mutableStateMapOf<Int, LocalDate>() }
    val marcasTicket = remember(ticket) { mutableStateMapOf<Int, Boolean>() }
    val ubicacionesTicket = remember(ticket) { mutableStateMapOf<Int, Ubicacion>() }
    var fechaLeida by remember { mutableStateOf<LocalDate?>(null) }
    var avisoFecha by remember { mutableStateOf<String?>(null) }
    // Lectura automática del ticket: firma del último fotograma y cuántos seguidos coinciden
    var firmaTicket by remember { mutableStateOf("") }
    var fotogramasEstables by remember { mutableIntStateOf(0) }

    // Al cambiar de modo o pulsar "Repetir" se vuelve a buscar.
    LaunchedEffect(modo, intento) {
        firmaTicket = ""
        fotogramasEstables = 0
        fase = FaseEscaner.BUSCANDO
        codigoLeido = null
        apuntandoFecha = false
        lineaFecha = null
        fechasTicket.clear()
        fechaLeida = null
        avisoFecha = null
    }
    // En modo código de barras, al leer un código se consulta el producto.
    LaunchedEffect(fase) {
        if (fase == FaseEscaner.DETECTADO && modo == ModoEscaner.BARRAS) {
            codigoLeido?.let(onCodigoDetectado)
        }
    }

    val detectado = fase == FaseEscaner.DETECTADO
    // Solo es un éxito si se leyó un código, o si el ticket se interpretó correctamente
    val exito = detectado && !apuntandoFecha && (modo == ModoEscaner.BARRAS || ticket is EstadoTicket.Listo)
    val colorMarco = if (exito) c.mint else Color.White.copy(alpha = 0.9f)
    val anchoMarco by animateDpAsState(if (modo == ModoEscaner.BARRAS) 270.dp else 300.dp)
    val altoMarco by animateDpAsState(if (modo == ModoEscaner.BARRAS) 150.dp else 420.dp)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(FONDO_CAMARA),
    ) {
        val centroY = maxHeight * 0.38f

        // Imagen de "cámara"
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF25382F), Color(0xFF0E1A14), Color(0xFF070D0A)),
                        center = Offset(constraints.maxWidth * 0.5f, constraints.maxHeight * 0.35f),
                        radius = constraints.maxHeight * 0.7f,
                    ),
                ),
        )

        // Cámara real: lee códigos de barras de forma continua y, en modo ticket, hace la foto al capturar
        CamaraEscaner(
            modifier = Modifier.fillMaxSize(),
            activa = !detectado && modo == ModoEscaner.BARRAS,
            linterna = linterna,
            onCodigoDetectado = { codigo ->
                if (codigo != ultimoAnadido) {
                    ultimoAnadido = null
                    codigoLeido = codigo
                    fase = FaseEscaner.DETECTADO
                }
            },
            solicitudCaptura = solicitudCaptura,
            recorte = RecorteCamara(
                izquierda = (1f - anchoMarco / maxWidth) / 2f,
                derecha = (1f + anchoMarco / maxWidth) / 2f,
                arriba = (centroY - altoMarco / 2) / maxHeight,
                abajo = (centroY + altoMarco / 2) / maxHeight,
            ),
            onTicketLeido = onTicketLeido,
            leyendoTexto = apuntandoFecha || (modo == ModoEscaner.TICKET && !detectado),
            onTextoVisto = { filas ->
                if (apuntandoFecha) {
                    // Apuntando a la fecha: en cuanto se lee una, se acepta sola
                    val f = ParserFechaCaducidad.buscar(filas, hoy)
                    if (f != null) {
                        lineaFecha?.let { fechasTicket[it] = f } ?: run { fechaLeida = f }
                        lineaFecha = null
                        apuntandoFecha = false
                    }
                } else if (modo == ModoEscaner.TICKET && !detectado) {
                    // Ticket: se considera visto entero cuando sale el TOTAL con productos y el
                    // resultado se repite en fotogramas seguidos. Entonces se hace la foto buena.
                    val r = ParserTicket.parsear(filas, hoy)
                    val completo = r.total != null && r.lineas.isNotEmpty()
                    val firma = if (completo) "${r.total}|${r.lineas.size}" else ""
                    fotogramasEstables = if (firma.isNotEmpty() && firma == firmaTicket) fotogramasEstables + 1 else 0
                    firmaTicket = firma
                    if (fotogramasEstables >= FOTOGRAMAS_ESTABLES_TICKET) {
                        onTicketLeyendo()
                        solicitudCaptura++
                        fase = FaseEscaner.DETECTADO
                    }
                }
            },
        )

        // Marco con esquinas y línea de escaneo
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = centroY - altoMarco / 2)
                .size(anchoMarco, altoMarco),
        ) {
            MarcoEscaneo(colorMarco = colorMarco, escaneando = !detectado || apuntandoFecha, colorLinea = c.mint)
            if (exito) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(c.mint),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Check, null, tint = Color(0xFF10281C), modifier = Modifier.size(30.dp))
                }
            }
        }

        Text(
            text = when {
                apuntandoFecha -> "Enfoca la fecha: se lee sola"
                detectado && modo == ModoEscaner.TICKET -> when (ticket) {
                    is EstadoTicket.Listo -> "Ticket leído"
                    is EstadoTicket.Error -> "No se pudo leer el ticket"
                    else -> "Leyendo ticket…"
                }
                detectado -> "Detectado"
                modo == ModoEscaner.BARRAS -> "Centra el código de barras en el marco"
                else -> "Ticket entero, plano y con buena luz: se lee solo"
            },
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = centroY + altoMarco / 2 + 22.dp)
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )

        // Barra superior
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            BotonCircular(descripcion = "Cerrar escáner", onClick = onCerrar) {
                Icon(Icons.Filled.Close, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            // Centro flexible: con letra muy grande se encoge y los botones de los lados siempre se ven
            Box(Modifier.weight(1f).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                val d = androidx.compose.ui.platform.LocalDensity.current
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides
                        androidx.compose.ui.unit.Density(d.density, d.fontScale.coerceAtMost(1.2f)),
                ) {
                    SelectorModo(modo = modo, onCambio = { modo = it })
                }
            }
            BotonCircular(
                descripcion = "Linterna",
                onClick = { linterna = !linterna },
                fondo = if (linterna) Color(0xFFFDE047) else Color.Black.copy(alpha = 0.4f),
            ) {
                IconoDibujado(Icono.RAYO, if (linterna) Color(0xFF171717) else Color.White, tamano = 20.dp)
            }
        }

        // Acciones mientras busca
        if (!detectado || apuntandoFecha) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (modo == ModoEscaner.TICKET && !apuntandoFecha) {
                    Text(
                        text = "Capturar ticket",
                        color = Color(0xFF171717),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable {
                                onTicketLeyendo()
                                solicitudCaptura++
                                fase = FaseEscaner.DETECTADO
                            }
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                    )
                } else if (apuntandoFecha) {
                    Text(
                        text = "Cancelar",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable {
                                apuntandoFecha = false
                                lineaFecha = null
                            }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    )
                } else {
                    Text(
                        text = "Introducir manualmente",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable { dialogoManual = true }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    )
                }
            }
        }

        // Hoja de resultado
        AnimatedVisibility(
            visible = detectado && !apuntandoFecha,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxHeight * 0.88f)
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(c.surface)
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(c.line),
                )
                Spacer(Modifier.height(16.dp))
                if (modo == ModoEscaner.BARRAS) {
                    HojaCodigoBarras(
                        borrador = borrador,
                        hoy = hoy,
                        onRepetir = { intento++ },
                        onAnadir = { cantidad, dias, ubicacion ->
                            onAnadirBorrador(cantidad, dias, ubicacion, seguirEscaneando, fechaLeida != null)
                            if (seguirEscaneando) {
                                ultimoAnadido = codigoLeido
                                anadidosSesion++
                                intento++ // vuelve a buscar el siguiente código
                            }
                        },
                        onAnadirAMano = { altaManual = codigoLeido.orEmpty() },
                        seguir = seguirEscaneando,
                        onSeguir = { seguirEscaneando = it },
                        anadidos = anadidosSesion,
                        fechaLeida = fechaLeida,
                        avisoFecha = avisoFecha,
                        onLeerFecha = {
                            avisoFecha = null
                            apuntandoFecha = true
                        },
                    )
                } else {
                    HojaTicket(
                        estado = ticket,
                        hoy = hoy,
                        onRepetir = {
                            onDescartarTicket()
                            intento++
                        },
                        marcada = { i, porDefecto -> marcasTicket[i] ?: porDefecto },
                        onAlternar = { i, actual -> marcasTicket[i] = !actual },
                        fechas = fechasTicket,
                        onEscanearFecha = { i ->
                            lineaFecha = i
                            apuntandoFecha = true
                        },
                        ubicaciones = ubicacionesTicket,
                        onCambiarUbicacion = { i, u -> ubicacionesTicket[i] = u },
                        onAnadir = onAnadirTicket,
                        onSoloGasto = onGuardarSoloGasto,
                    )
                }
            }
        }
    }

    if (dialogoManual) {
        DialogoCodigoManual(
            onCancelar = { dialogoManual = false },
            onBuscar = { codigo ->
                dialogoManual = false
                codigoLeido = codigo
                fase = FaseEscaner.DETECTADO
            },
            onSinCodigo = {
                dialogoManual = false
                codigoLeido = null
                fase = FaseEscaner.DETECTADO
                altaManual = ""
            },
        )
    }
    altaManual?.let { codigo ->
        DialogoAlimento(
            titulo = "Añadir a mano",
            textoGuardar = "Continuar",
            inicial = DatosAlimento("", 1, Categoria.OTROS),
            sugerirCategoria = ParserTicket::categoriaDe,
            onGuardar = { datos ->
                altaManual = null
                onAltaManual(datos, codigo)
            },
            onCancelar = { altaManual = null },
        )
    }
}

@Composable
internal fun MarcoEscaneo(colorMarco: Color, escaneando: Boolean, colorLinea: Color) {
    val transicion = rememberInfiniteTransition()
    val progreso by transicion.animateFloat(
        initialValue = 0.06f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(1_100, easing = LinearEasing), RepeatMode.Reverse),
    )

    Canvas(Modifier.fillMaxSize()) {
        val grosor = 4.dp.toPx()
        val largo = 30.dp.toPx()
        val radio = 16.dp.toPx()
        val m = grosor / 2

        fun esquina(x: Float, y: Float, sx: Float, sy: Float) {
            val ruta = Path().apply {
                moveTo(x, y + sy * largo)
                lineTo(x, y + sy * radio)
                quadraticTo(x, y, x + sx * radio, y)
                lineTo(x + sx * largo, y)
            }
            drawPath(ruta, colorMarco, style = Stroke(width = grosor, cap = StrokeCap.Round))
        }
        esquina(m, m, 1f, 1f)
        esquina(size.width - m, m, -1f, 1f)
        esquina(m, size.height - m, 1f, -1f)
        esquina(size.width - m, size.height - m, -1f, -1f)

        if (escaneando) {
            val y = size.height * progreso
            val inicio = Offset(12.dp.toPx(), y)
            val fin = Offset(size.width - 12.dp.toPx(), y)
            drawLine(colorLinea.copy(alpha = 0.3f), inicio, fin, strokeWidth = 8.dp.toPx(), cap = StrokeCap.Round)
            drawLine(colorLinea, inicio, fin, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

@Composable
private fun BotonCircular(
    descripcion: String,
    onClick: () -> Unit,
    fondo: Color = Color.Black.copy(alpha = 0.4f),
    contenido: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(fondo)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        contenido()
    }
}

@Composable
private fun SelectorModo(modo: ModoEscaner, onCambio: (ModoEscaner) -> Unit) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(4.dp),
    ) {
        OpcionModo("Código de barras", Icono.BARRAS, modo == ModoEscaner.BARRAS) { onCambio(ModoEscaner.BARRAS) }
        OpcionModo("Ticket", Icono.TICKET, modo == ModoEscaner.TICKET) { onCambio(ModoEscaner.TICKET) }
    }
}

@Composable
private fun RowScope.OpcionModo(texto: String, icono: Icono, activo: Boolean, onClick: () -> Unit) {
    val color = if (activo) Color(0xFF171717) else Color.White.copy(alpha = 0.8f)
    Row(
        modifier = Modifier
            .weight(1f, fill = false)
            .clip(CircleShape)
            .background(if (activo) Color.White else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        IconoDibujado(icono, color, tamano = 16.dp)
        Text(texto, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HojaCodigoBarras(
    borrador: Borrador,
    hoy: LocalDate,
    onRepetir: () -> Unit,
    onAnadir: (cantidad: Int, dias: Int, ubicacion: Ubicacion) -> Unit,
    fechaLeida: LocalDate?,
    avisoFecha: String?,
    onLeerFecha: () -> Unit,
    onAnadirAMano: () -> Unit,
    seguir: Boolean,
    onSeguir: (Boolean) -> Unit,
    anadidos: Int,
) {
    val c = Nevera.colores
    when (borrador) {
        Borrador.Ninguno, Borrador.Buscando -> Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(color = c.brand, strokeWidth = 3.dp, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Text("Buscando producto…", color = c.muted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }

        is Borrador.Error -> Column {
            Text(
                text = "No se pudo añadir",
                color = c.danger,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(borrador.mensaje, color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(16.dp))
            BotonPrimario("Añadirlo a mano", onAnadirAMano, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            BotonSecundario("Probar con otro código", onRepetir, Modifier.fillMaxWidth())
        }

        is Borrador.Listo -> {
            val alimento = borrador.alimento
            var cantidad by remember(alimento.id) { mutableIntStateOf(alimento.unidades()) }
            var ubicacion by remember(alimento.id) { mutableStateOf(alimento.ubicacion) }
            var dias by remember(alimento.id) { mutableIntStateOf(max(0, alimento.diasRestantes(hoy))) }

            LaunchedEffect(fechaLeida) {
                fechaLeida?.let { dias = hoy.daysUntil(it).coerceIn(0, 1825) }
            }
            Text(
                text = "PRODUCTO DETECTADO",
                color = c.ok,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = alimento.nombre,
                color = c.ink,
                fontSize = 21.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "EAN ${alimento.codigoBarras}",
                color = c.muted,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
            )
            Spacer(Modifier.height(16.dp))

            Column(Modifier.fillMaxWidth().tarjeta()) {
                FilaDato("Categoría") {
                    Text(
                        text = alimento.categoria.etiqueta,
                        color = c.brand,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.soft)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
                if (alimento.sinGluten) {
                    HorizontalDivider(color = c.line)
                    FilaDato("Gluten") {
                        Text(
                            text = "Sin gluten",
                            color = c.ok,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(c.soft)
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }
                HorizontalDivider(color = c.line)
                FilaDato("Cantidad") { Stepper(cantidad, { cantidad = it }) }
                HorizontalDivider(color = c.line)
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text("Guardar en", color = c.muted, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    SelectorUbicacion(ubicacion, { u ->
                        ubicacion = u
                        // Congelador y despensa alargan la vida útil estimada (nunca la acortan)
                        if (u.diasMinimos > 0) dias = max(dias, u.diasMinimos)
                    })
                }
                HorizontalDivider(color = c.line)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Caduca en", color = c.muted, fontSize = 13.sp)
                        Text(
                            text = (if (fechaLeida != null) "Leída del envase · " else "") + fechaCorta(hoy.plus(DatePeriod(days = dias))),
                            color = c.muted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    Stepper(dias, { dias = it }, minimo = 0, maximo = 1825, sufijo = " d")
                }
            }

            Spacer(Modifier.height(12.dp))
            BotonSecundario(
                "Leer fecha del envase",
                { onLeerFecha() },
                Modifier.fillMaxWidth(),
            )
            if (avisoFecha != null) {
                Text(avisoFecha, color = c.danger, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Seguir escaneando", color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (anadidos > 0) "$anadidos añadidos en esta sesión" else "Tras añadir, sigue con el siguiente",
                        color = c.muted,
                        fontSize = 11.sp,
                    )
                }
                Switch(checked = seguir, onCheckedChange = onSeguir)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BotonSecundario("Repetir", onRepetir)
                BotonPrimario("Añadir a ${ubicacion.etiqueta.lowercase()}", { onAnadir(cantidad, dias, ubicacion) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HojaTicket(
    estado: EstadoTicket,
    hoy: LocalDate,
    onRepetir: () -> Unit,
    marcada: (Int, Boolean) -> Boolean,
    onAlternar: (Int, Boolean) -> Unit,
    fechas: Map<Int, LocalDate>,
    onEscanearFecha: (Int) -> Unit,
    ubicaciones: Map<Int, Ubicacion>,
    onCambiarUbicacion: (Int, Ubicacion) -> Unit,
    onAnadir: (List<Alimento>, Double?, List<LineaCompra>) -> Unit,
    onSoloGasto: (Double) -> Unit,
) {
    val c = Nevera.colores
    when (estado) {
        EstadoTicket.Ninguno, EstadoTicket.Leyendo -> Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(color = c.brand, strokeWidth = 3.dp, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Text("Leyendo ticket…", color = c.muted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }

        is EstadoTicket.Error -> Column {
            Text(
                text = "NO SE PUDO LEER",
                color = c.danger,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(estado.mensaje, color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            TextoLeido(estado.filas)
            Spacer(Modifier.height(16.dp))
            BotonSecundario("Intentarlo otra vez", onRepetir, Modifier.fillMaxWidth())
        }

        is EstadoTicket.Listo -> {
            val ediciones = remember(estado) { mutableStateMapOf<Int, EdicionLinea>() }
            var editando by remember(estado) { mutableStateOf<Int?>(null) }
            val lineas = estado.lineas.mapIndexed { i, l -> ediciones[i]?.let { l.editada(it) } ?: l }
            editando?.let { i ->
                DialogoEditarLinea(
                    inicial = lineas[i].comoEdicion(),
                    onGuardar = { ediciones[i] = it; editando = null },
                    onCancelar = { editando = null },
                )
            }
            val estaMarcada = { i: Int -> marcada(i, lineas[i].reconocido) }
            val total = lineas.indices.count { estaMarcada(it) }
            val sinReconocer = lineas.count { !it.reconocido }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "TICKET LEÍDO",
                        color = c.ok,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${lineas.size} ${if (lineas.size == 1) "producto encontrado" else "productos encontrados"}",
                        color = c.ink,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    estado.total?.let {
                        Text("Total $it", color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                    }
                }
            }
            if (sinReconocer > 0) {
                Text(
                    text = "Hemos dejado sin marcar $sinReconocer que no sabemos si son comida. Revísalos.",
                    color = c.warn,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.warnSoft)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            TextoLeido(estado.filas)
            Spacer(Modifier.height(12.dp))

            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 240.dp)
                    .tarjeta()
                    .verticalScroll(rememberScrollState()),
            ) {
                lineas.forEachIndexed { i, linea ->
                    if (i > 0) HorizontalDivider(color = c.line)
                    val alimento = linea.alimento
                    val sitio = ubicaciones[i] ?: alimento.ubicacion
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAlternar(i, estaMarcada(i)) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val forma = RoundedCornerShape(6.dp)
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(forma)
                                .background(if (estaMarcada(i)) c.brand else Color.Transparent)
                                .border(2.dp, if (estaMarcada(i)) c.brand else c.line, forma),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (estaMarcada(i)) Icon(Icons.Filled.Check, null, tint = c.brandInk, modifier = Modifier.size(14.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = alimento.nombre,
                                color = c.ink,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val fecha = fechas[i]
                            val dias = if (fecha != null) hoy.daysUntil(fecha) else max(alimento.diasRestantes(hoy), sitio.diasMinimos)
                            val detalle = "${alimento.cantidad}" +
                                (linea.importe?.let { " · ${formatearEuros(it)}" } ?: "") +
                                " · ${alimento.categoria.etiqueta} · caduca en $dias días" +
                                (if (alimento.sinGluten) " · Sin gluten" else "") +
                                if (fecha != null) " ✓" else ""
                            Text(
                                text = if (linea.reconocido) detalle else "$detalle · revisar",
                                color = if (linea.reconocido) c.muted else c.warn,
                                fontSize = 11.sp,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = sitio.etiqueta,
                                color = c.ink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .clip(CircleShape)
                                    .background(c.soft)
                                    .clickable { onCambiarUbicacion(i, Ubicacion.entries[(sitio.ordinal + 1) % Ubicacion.entries.size]) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                            Text(
                                text = "Editar",
                                color = c.brand,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .clip(CircleShape)
                                    .background(c.soft)
                                    .clickable { editando = i }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                            Text(
                                text = if (fechas[i] != null) "Repetir fecha" else "Escanear fecha",
                                color = c.brand,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .clip(CircleShape)
                                    .background(c.soft)
                                    .clickable { onEscanearFecha(i) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            // Total gastado: se rellena con el total leído y se puede corregir antes de guardarlo en el informe mensual
            var textoGasto by remember(estado) {
                mutableStateOf(estado.totalImporte?.let { formatearEuros(it).removeSuffix(" €") } ?: "")
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = textoGasto,
                onValueChange = { nuevo -> textoGasto = nuevo.filter { it.isDigit() || it == ',' || it == '.' }.take(9) },
                label = { Text("Total gastado (€) · para el informe mensual") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BotonSecundario("Repetir", onRepetir)
                BotonPrimario(
                    texto = "Añadir $total ${if (total == 1) "producto" else "productos"}",
                    onClick = {
                        onAnadir(
                            lineas.mapIndexedNotNull { i, l ->
                                if (!estaMarcada(i)) {
                                    null
                                } else {
                                    val sitio = ubicaciones[i] ?: l.alimento.ubicacion
                                    val base = l.alimento.copy(ubicacion = sitio)
                                    val fechaLeida = fechas[i]
                                    when {
                                        fechaLeida != null -> base.copy(fechaCaducidad = fechaLeida, fechaLeida = true)
                                        // Congelador o despensa alargan la caducidad estimada (nunca la acortan)
                                        sitio.diasMinimos > 0 ->
                                            base.copy(fechaCaducidad = maxOf(base.fechaCaducidad, hoy.plus(DatePeriod(days = sitio.diasMinimos))))
                                        else -> base
                                    }
                                }
                            },
                            ParserTicket.importeDeTexto(textoGasto)?.takeIf { it > 0.0 },
                            lineas.mapIndexedNotNull { i, l ->
                                val importe = l.importe
                                if (!estaMarcada(i) || importe == null || importe <= 0.0) null
                                else LineaCompra(hoy, l.alimento.nombre, l.alimento.unidades(), importe)
                            },
                        )
                    },
                    modifier = Modifier.weight(1f),
                    habilitado = total > 0,
                )
            }
            // Solo el total para el informe, sin meter ningún producto en la nevera
            val soloGasto = ParserTicket.importeDeTexto(textoGasto)?.takeIf { it > 0.0 }
            if (soloGasto != null) {
                Spacer(Modifier.height(10.dp))
                BotonSecundario(
                    "Solo guardar el gasto (${formatearEuros(soloGasto)})",
                    { onSoloGasto(soloGasto) },
                    Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun DialogoEditarLinea(inicial: EdicionLinea, onGuardar: (EdicionLinea) -> Unit, onCancelar: () -> Unit) {
    var nombre by remember { mutableStateOf(inicial.nombre) }
    var unidades by remember { mutableStateOf(inicial.unidades.toString()) }
    var importe by remember { mutableStateOf(inicial.importe?.let { formatearEuros(it).removeSuffix(" €") } ?: "") }
    val uds = unidades.toIntOrNull()?.takeIf { it in 1..99 }
    val valido = nombre.isNotBlank() && uds != null
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Corregir línea") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it.take(60) },
                    label = { Text("Nombre") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = unidades,
                    onValueChange = { nuevo -> unidades = nuevo.filter { it.isDigit() }.take(2) },
                    label = { Text("Unidades") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    value = importe,
                    onValueChange = { nuevo -> importe = nuevo.filter { it.isDigit() || it == ',' || it == '.' }.take(9) },
                    label = { Text("Importe de la línea (€)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onGuardar(EdicionLinea(nombre, uds ?: 1, ParserTicket.importeDeTexto(importe))) },
                enabled = valido,
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } },
    )
}

@Composable
private fun FilaDato(titulo: String, contenido: @Composable () -> Unit) {
    val c = Nevera.colores
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(titulo, color = c.muted, fontSize = 13.sp)
        contenido()
    }
}

@Composable
internal fun BotonPrimario(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
) {
    val c = Nevera.colores
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (habilitado) c.brand else c.brand.copy(alpha = 0.4f))
            .then(if (habilitado) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(texto, color = c.brandInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun BotonSecundario(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Nevera.colores
    val forma = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .clip(forma)
            .background(c.surface2)
            .border(1.dp, c.line, forma)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(texto, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DialogoCodigoManual(onCancelar: () -> Unit, onBuscar: (String) -> Unit, onSinCodigo: () -> Unit) {
    var texto by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Introducir código") },
        text = {
            OutlinedTextField(
                value = texto,
                onValueChange = { nuevo -> texto = nuevo.filter { it.isDigit() }.take(14) },
                singleLine = true,
                label = { Text("Código de barras (EAN)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = {
            TextButton(onClick = { onBuscar(texto) }, enabled = texto.length >= 8) { Text("Buscar") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onSinCodigo) { Text("No tiene código") }
                TextButton(onClick = onCancelar) { Text("Cancelar") }
            }
        },
    )
}

/** Desplegable con el texto exacto que leyó el OCR, para ver por qué falla una lectura. */
@Composable
private fun TextoLeido(filas: List<String>) {
    if (filas.isEmpty()) return
    val c = Nevera.colores
    var abierto by remember { mutableStateOf(false) }
    Text(
        text = if (abierto) "Ocultar texto leído" else "Ver texto leído (${filas.size} filas)",
        color = c.muted,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 8.dp).clip(CircleShape).clickable { abierto = !abierto }.padding(vertical = 4.dp),
    )
    if (abierto) {
        // Mantén pulsado para seleccionar y copiar el texto
        androidx.compose.foundation.text.selection.SelectionContainer {
            Text(
                text = filas.mapIndexed { i, f -> "${i + 1}| $f" }.joinToString("\n"),
                color = c.ink,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.surface2)
                    .verticalScroll(rememberScrollState())
                    .padding(10.dp),
            )
        }
    }
}

