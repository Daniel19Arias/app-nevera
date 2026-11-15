package com.example.appnevera.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.example.appnevera.ticket.reconocerFilas
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.Executors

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
) {
    val contexto = LocalContext.current

    fun tienePermiso() =
        ContextCompat.checkSelfPermission(contexto, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    var permitido by remember { mutableStateOf(tienePermiso()) }
    val pedirPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permitido = it
    }

    // La primera vez se pide el permiso; al volver de Ajustes se vuelve a comprobar.
    LaunchedEffect(Unit) { if (!permitido) pedirPermiso.launch(Manifest.permission.CAMERA) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { permitido = tienePermiso() }

    if (permitido) {
        VistaCamara(modifier, activa, linterna, onCodigoDetectado, solicitudCaptura, onTicketLeido, leyendoTexto, onTextoVisto)
    } else {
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
            TextButton(onClick = { pedirPermiso.launch(Manifest.permission.CAMERA) }) {
                Text("Permitir cámara", color = Color(0xFF4CE0B3), fontWeight = FontWeight.Bold)
            }
            TextButton(
                onClick = {
                    contexto.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.fromParts("package", contexto.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                },
            ) {
                Text("Abrir ajustes", color = Color.White.copy(alpha = 0.8f))
            }
        }
    }
}

@Composable
private fun VistaCamara(
    modifier: Modifier,
    activa: Boolean,
    linterna: Boolean,
    onCodigoDetectado: (String) -> Unit,
    solicitudCaptura: Int,
    onTicketLeido: (List<String>?) -> Unit,
    leyendoTexto: Boolean,
    onTextoVisto: (List<String>) -> Unit,
) {
    val contexto = LocalContext.current
    val alLeerTicket by rememberUpdatedState(onTicketLeido)
    val captura = remember {
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build()
    }
    val reconocedor = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    DisposableEffect(reconocedor) { onDispose { reconocedor.close() } }
    val ciclo = LocalLifecycleOwner.current
    val activaActual by rememberUpdatedState(activa)
    val alDetectar by rememberUpdatedState(onCodigoDetectado)
    val leyendoTextoActual by rememberUpdatedState(leyendoTexto)
    val alVerTexto by rememberUpdatedState(onTextoVisto)
    var camara by remember { mutableStateOf<Camera?>(null) }

    val vista = remember {
        PreviewView(contexto).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
    }

    DisposableEffect(ciclo) {
        val hilo = Executors.newSingleThreadExecutor()
        val lector = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(
                    Barcode.FORMAT_EAN_13,
                    Barcode.FORMAT_EAN_8,
                    Barcode.FORMAT_UPC_A,
                    Barcode.FORMAT_UPC_E,
                )
                .build(),
        )
        val analisis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()

        @androidx.annotation.OptIn(ExperimentalGetImage::class)
        fun analizar(imagen: ImageProxy) {
            val medio = imagen.image
            if (medio != null && leyendoTextoActual) {
                // Modo fecha: OCR continuo sobre cada fotograma
                reconocerFilas(InputImage.fromMediaImage(medio, imagen.imageInfo.rotationDegrees), reconocedor) { filas ->
                    imagen.close()
                    if (filas != null && leyendoTextoActual) alVerTexto(filas)
                }
                return
            }
            if (medio == null || !activaActual) {
                imagen.close()
                return
            }
            lector.process(InputImage.fromMediaImage(medio, imagen.imageInfo.rotationDegrees))
                .addOnSuccessListener { codigos ->
                    val valor = codigos.firstNotNullOfOrNull { it.rawValue }
                    if (valor != null && activaActual) alDetectar(valor)
                }
                .addOnCompleteListener { imagen.close() }
        }
        analisis.setAnalyzer(hilo, ::analizar)

        val futuro = ProcessCameraProvider.getInstance(contexto)
        futuro.addListener(
            {
                val proveedor = futuro.get()
                val previa = Preview.Builder().build().also { it.surfaceProvider = vista.surfaceProvider }
                proveedor.unbindAll()
                camara = proveedor.bindToLifecycle(
                    ciclo,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    previa,
                    analisis,
                    captura,
                )
            },
            ContextCompat.getMainExecutor(contexto),
        )

        onDispose {
            analisis.clearAnalyzer()
            runCatching { futuro.get().unbindAll() }
            camara = null
            hilo.shutdown()
            lector.close()
        }
    }

    LaunchedEffect(camara, linterna) {
        camara?.cameraControl?.enableTorch(linterna)
    }

    // Cada vez que sube el contador se hace una foto y se lee el ticket.
    LaunchedEffect(solicitudCaptura) {
        if (solicitudCaptura > 0) {
            fotografiarTicket(captura, contexto, reconocedor) { filas -> alLeerTicket(filas) }
        }
    }

    AndroidView(factory = { vista }, modifier = modifier.fillMaxSize())
}

@androidx.annotation.OptIn(ExperimentalGetImage::class)
private fun fotografiarTicket(
    captura: ImageCapture,
    contexto: Context,
    reconocedor: TextRecognizer,
    alTerminar: (List<String>?) -> Unit,
) {
    captura.takePicture(
        ContextCompat.getMainExecutor(contexto),
        object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(imagen: ImageProxy) {
                val medio = imagen.image
                if (medio == null) {
                    imagen.close()
                    alTerminar(null)
                    return
                }
                val entrada = InputImage.fromMediaImage(medio, imagen.imageInfo.rotationDegrees)
                reconocerFilas(entrada, reconocedor) { filas ->
                    imagen.close()
                    alTerminar(filas)
                }
            }

            override fun onError(exception: ImageCaptureException) {
                alTerminar(null)
            }
        },
    )
}
