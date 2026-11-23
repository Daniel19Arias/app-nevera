package com.example.appnevera

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.example.appnevera.data.supabase.SupabaseConfig
import com.example.appnevera.ui.App
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val pedirPermisoNotificaciones =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= 33) {
            pedirPermisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener {
                Log.d("FCM_TOKEN", "token obtenido")
                guardarTokenPendiente(applicationContext, it)
            }
            .addOnFailureListener { Log.w("FCM_TOKEN", "no se pudo obtener token", it) }

        // Vacío si no has rellenado secrets.properties: entonces la app va en modo demostración.
        val config = SupabaseConfig.desdeCampos(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY)

        setContent {
            App(
                config,
                AlmacenSesionAndroid(applicationContext),
                preferencias = AlmacenPreferenciasAndroid(applicationContext),
                alIniciarSesion = { tokenSesion ->
                    val acceso = tokenSesion() ?: return@App
                    withContext(Dispatchers.IO) { registrarTokenPendiente(applicationContext, acceso) }
                },
                alCambiarAlimentos = { alimentos, hoy -> actualizarWidgetCaducidad(applicationContext, alimentos, hoy) },
                alCerrarSesion = { acceso ->
                    borrarWidgetCaducidad(applicationContext)
                    if (acceso != null) withContext(Dispatchers.IO) { borrarTokenRegistrado(applicationContext, acceso) }
                },
            )
        }
    }

}
