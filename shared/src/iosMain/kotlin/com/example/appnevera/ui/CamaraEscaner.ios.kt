package com.example.appnevera.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.interop.UIKitView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.appnevera.domain.ticket.LineaOcr
import com.example.appnevera.domain.ticket.agruparEnFilas
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.useContents
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureMetadataOutput
import platform.AVFoundation.AVCaptureMetadataOutputObjectsDelegateProtocol
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCapturePhoto
import platform.AVFoundation.AVCapturePhotoCaptureDelegateProtocol
import platform.AVFoundation.AVCapturePhotoOutput
import platform.AVFoundation.AVCapturePhotoSettings
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureSessionPresetPhoto
import platform.AVFoundation.AVCaptureTorchModeOff
import platform.AVFoundation.AVCaptureTorchModeOn
import platform.AVFoundation.AVCaptureVideoDataOutput
import platform.AVFoundation.AVCaptureVideoDataOutputSampleBufferDelegateProtocol
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVMetadataMachineReadableCodeObject
import platform.AVFoundation.AVMetadataObjectTypeEAN13Code
import platform.AVFoundation.AVMetadataObjectTypeEAN8Code
import platform.AVFoundation.AVMetadataObjectTypeUPCECode
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.fileDataRepresentation
import platform.AVFoundation.hasTorch
import platform.AVFoundation.requestAccessForMediaType
import platform.AVFoundation.torchMode
import platform.CoreFoundation.CFAbsoluteTimeGetCurrent
import platform.CoreGraphics.CGRect
import platform.CoreMedia.CMSampleBufferRef
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UIKit.UIView
import platform.Vision.VNImageRequestHandler
import platform.Vision.VNRecognizeTextRequest
import platform.Vision.VNRecognizedText
import platform.Vision.VNRecognizedTextObservation
import platform.Vision.VNRequestTextRecognitionLevelAccurate
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_queue_create

/*
 * Cámara de iOS: AVFoundation (vista previa, códigos de barras, foto) + Vision (OCR).
 *
 * OJO: escrito sin poder compilarlo (no hay Mac). Puede necesitar retoques de firmas
 * al compilar en macOS. Ver iosApp/README.md.
 */

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun CamaraEscaner(
    modifier: Modifier,
    activa: Boolean,
    linterna: Boolean,
    onCodigoDetectado: (String) -> Unit,
    solicitudCaptura: Int,
    onTicketLeido: (List<String>?) -> Unit,
    leyendoTexto: Boolean,
    onTextoVisto: (List<String>) -> Unit,
    recorte: RecorteCamara?, // pendiente en iOS: de momento lee toda la imagen
) {
    var estado by remember {
        mutableStateOf(AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo))
    }
    LaunchedEffect(Unit) {
        if (estado == AVAuthorizationStatusNotDetermined) {
            AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { _ ->
                dispatch_async(dispatch_get_main_queue()) {
                    estado = AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)
                }
            }
        }
    }

    if (estado != AVAuthorizationStatusAuthorized) {
        Column(
            modifier = modifier.padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Necesitamos acceso a la cámara para leer los códigos de barras",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
            TextButton(
                onClick = {
                    NSURL.URLWithString(UIApplicationOpenSettingsURLString)?.let {
                        UIApplication.sharedApplication.openURL(it)
                    }
                },
            ) {
                Text("Abrir ajustes", color = Color(0xFF4CE0B3), fontWeight = FontWeight.Bold)
            }
        }
        return
    }

    val activaActual by rememberUpdatedState(activa)
    val leyendoActual by rememberUpdatedState(leyendoTexto)
    val alCodigo by rememberUpdatedState(onCodigoDetectado)
    val alTicket by rememberUpdatedState(onTicketLeido)
    val alTexto by rememberUpdatedState(onTextoVisto)

    val controlador = remember {
        ControladorCamara(
            codigoActivo = { activaActual },
            textoActivo = { leyendoActual },
            alCodigo = { alCodigo(it) },
            alTicket = { alTicket(it) },
            alTexto = { alTexto(it) },
        )
    }
    DisposableEffect(Unit) {
        controlador.iniciar()
        onDispose { controlador.detener() }
    }
    LaunchedEffect(linterna) { controlador.linterna(linterna) }
    LaunchedEffect(solicitudCaptura) {
        if (solicitudCaptura > 0) controlador.fotografiar()
    }

    UIKitView(
        factory = { controlador.vista },
        modifier = modifier,
        onResize = { _, rect -> controlador.ajustarVista(rect) },
    )
}

@OptIn(ExperimentalForeignApi::class)
private class ControladorCamara(
    private val codigoActivo: () -> Boolean,
    private val textoActivo: () -> Boolean,
    private val alCodigo: (String) -> Unit,
    private val alTicket: (List<String>?) -> Unit,
    private val alTexto: (List<String>) -> Unit,
) : NSObject(),
    AVCaptureMetadataOutputObjectsDelegateProtocol,
    AVCaptureVideoDataOutputSampleBufferDelegateProtocol,
    AVCapturePhotoCaptureDelegateProtocol {

    private val sesion = AVCaptureSession()
    private val dispositivo = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo)
    private val salidaFoto = AVCapturePhotoOutput()
    private val capa = AVCaptureVideoPreviewLayer(session = sesion).apply {
        videoGravity = AVLayerVideoGravityResizeAspectFill
    }
    private val colaOcr = dispatch_queue_create("nevera.ocr", null)
    private var ultimoOcr = 0.0
    private var configurada = false

    val vista: UIView = UIView().also { it.layer.addSublayer(capa) }

    fun ajustarVista(rect: CValue<CGRect>) {
        capa.frame = rect
    }

    fun iniciar() {
        if (!configurada) configurar()
        dispatch_async(dispatch_get_global_queue(0, 0u)) {
            if (!sesion.running) sesion.startRunning()
        }
    }

    fun detener() {
        dispatch_async(dispatch_get_global_queue(0, 0u)) {
            if (sesion.running) sesion.stopRunning()
        }
    }

    private fun configurar() {
        val camara = dispositivo ?: return
        memScoped {
            val error = alloc<ObjCObjectVar<NSError?>>()
            val entrada = AVCaptureDeviceInput.deviceInputWithDevice(camara, error.ptr) ?: return
            sesion.beginConfiguration()
            sesion.sessionPreset = AVCaptureSessionPresetPhoto
            if (sesion.canAddInput(entrada)) sesion.addInput(entrada)

            val metadatos = AVCaptureMetadataOutput()
            if (sesion.canAddOutput(metadatos)) {
                sesion.addOutput(metadatos)
                metadatos.setMetadataObjectsDelegate(this@ControladorCamara, dispatch_get_main_queue())
                metadatos.metadataObjectTypes = listOf(
                    AVMetadataObjectTypeEAN13Code,
                    AVMetadataObjectTypeEAN8Code,
                    AVMetadataObjectTypeUPCECode,
                )
            }

            val video = AVCaptureVideoDataOutput()
            video.alwaysDiscardsLateVideoFrames = true
            if (sesion.canAddOutput(video)) {
                sesion.addOutput(video)
                video.setSampleBufferDelegate(this@ControladorCamara, colaOcr)
            }

            if (sesion.canAddOutput(salidaFoto)) sesion.addOutput(salidaFoto)
            sesion.commitConfiguration()
        }
        configurada = true
    }

    fun linterna(encendida: Boolean) {
        val camara = dispositivo ?: return
        if (!camara.hasTorch) return
        memScoped {
            val error = alloc<ObjCObjectVar<NSError?>>()
            if (camara.lockForConfiguration(error.ptr)) {
                camara.torchMode = if (encendida) AVCaptureTorchModeOn else AVCaptureTorchModeOff
                camara.unlockForConfiguration()
            }
        }
    }

    fun fotografiar() {
        salidaFoto.capturePhotoWithSettings(AVCapturePhotoSettings.photoSettings(), delegate = this)
    }

    // ---- Códigos de barras ----
    override fun captureOutput(
        output: AVCaptureOutput,
        didOutputMetadataObjects: List<*>,
        fromConnection: AVCaptureConnection,
    ) {
        if (!codigoActivo()) return
        val valor = didOutputMetadataObjects
            .firstNotNullOfOrNull { (it as? AVMetadataMachineReadableCodeObject)?.stringValue }
        if (valor != null) alCodigo(valor)
    }

    // ---- OCR continuo (fecha de caducidad) ----
    override fun captureOutput(
        output: AVCaptureOutput,
        didOutputSampleBuffer: CMSampleBufferRef?,
        fromConnection: AVCaptureConnection,
    ) {
        if (!textoActivo() || didOutputSampleBuffer == null) return
        val ahora = CFAbsoluteTimeGetCurrent()
        if (ahora - ultimoOcr < 0.35) return
        ultimoOcr = ahora

        // La cámara trasera entrega el fotograma girado: orientación "derecha" (6)
        val manejador = VNImageRequestHandler(
            cMSampleBuffer = didOutputSampleBuffer,
            orientation = 6u,
            options = emptyMap<Any?, Any?>(),
        )
        val filas = reconocer(manejador)
        if (filas != null) {
            dispatch_async(dispatch_get_main_queue()) { alTexto(filas) }
        }
    }

    // ---- Foto del ticket ----
    override fun captureOutput(
        output: AVCapturePhotoOutput,
        didFinishProcessingPhoto: AVCapturePhoto,
        error: NSError?,
    ) {
        val datos: NSData? = if (error == null) didFinishProcessingPhoto.fileDataRepresentation() else null
        val filas = datos?.let { reconocer(VNImageRequestHandler(data = it, options = emptyMap<Any?, Any?>())) }
        dispatch_async(dispatch_get_main_queue()) { alTicket(filas) }
    }

    private fun reconocer(manejador: VNImageRequestHandler): List<String>? {
        val peticion = VNRecognizeTextRequest()
        peticion.recognitionLevel = VNRequestTextRecognitionLevelAccurate
        peticion.usesLanguageCorrection = false
        val correcto = memScoped {
            val error = alloc<ObjCObjectVar<NSError?>>()
            manejador.performRequests(listOf(peticion), error.ptr)
        }
        if (!correcto) return null

        val lineas = (peticion.results ?: emptyList<Any?>()).mapNotNull { resultado ->
            val observacion = resultado as? VNRecognizedTextObservation ?: return@mapNotNull null
            val texto = (observacion.topCandidates(1u).firstOrNull() as? VNRecognizedText)?.string
                ?: return@mapNotNull null
            // boundingBox está normalizado (0..1) y con el origen abajo a la izquierda
            observacion.boundingBox.useContents {
                LineaOcr(
                    texto = texto,
                    izquierda = (origin.x * 1000).toInt(),
                    arriba = ((1.0 - (origin.y + size.height)) * 1000).toInt(),
                    derecha = ((origin.x + size.width) * 1000).toInt(),
                    abajo = ((1.0 - origin.y) * 1000).toInt(),
                )
            }
        }
        return agruparEnFilas(lineas)
    }
}
