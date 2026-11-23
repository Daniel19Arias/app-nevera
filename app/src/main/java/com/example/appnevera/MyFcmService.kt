package com.example.appnevera

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import java.net.HttpURLConnection
import java.net.URL

class MyFcmService : FirebaseMessagingService() {

    // Se registra cuando el usuario abre la app con sesión (ver MainActivity).
    override fun onNewToken(token: String) {
        guardarTokenPendiente(this, token)
    }

    // Solo se llama con la app en primer plano; en segundo plano FCM muestra la notificación solo.
    override fun onMessageReceived(message: RemoteMessage) {
        val n = message.notification ?: return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CANAL, "Caducidad", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        val notif = NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(n.title)
            .setContentText(n.body)
            .setAutoCancel(true)
            .build()
        nm.notify(System.currentTimeMillis().toInt(), notif)
    }

    private companion object {
        const val CANAL = "caducidad"
    }
}

private const val PREFS_FCM = "fcm"
private const val CLAVE_PENDIENTE = "pendiente"

/** Guarda el token FCM hasta que haya un usuario con sesión que pueda registrarlo. */
fun guardarTokenPendiente(context: Context, token: String) {
    context.applicationContext.getSharedPreferences(PREFS_FCM, Context.MODE_PRIVATE)
        .edit().putString(CLAVE_PENDIENTE, token).apply()
}

/** Llama a un RPC de Supabase con el token del dispositivo. Bloquea: usar en hilo de fondo. */
private fun llamarRpcToken(rpc: String, token: String, accessToken: String) {
    if (!BuildConfig.SUPABASE_URL.startsWith("https://") || BuildConfig.SUPABASE_KEY.isBlank()) return
    runCatching {
        val url = URL(BuildConfig.SUPABASE_URL.trimEnd('/') + "/rest/v1/rpc/" + rpc)
        val c = url.openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10000
            c.readTimeout = 10000
            c.requestMethod = "POST"
            c.setRequestProperty("apikey", BuildConfig.SUPABASE_KEY)
            c.setRequestProperty("Authorization", "Bearer $accessToken")
            c.setRequestProperty("Content-Type", "application/json")
            c.doOutput = true
            c.outputStream.use { it.write(org.json.JSONObject().put("t", token).toString().toByteArray()) }
            val code = c.responseCode
            if (code !in 200..299 && BuildConfig.DEBUG) android.util.Log.w("FCM_TOKEN", "$rpc HTTP $code")
        } finally {
            c.disconnect()
        }
    }.onFailure { if (BuildConfig.DEBUG) android.util.Log.w("FCM_TOKEN", "error") }
}

/** Registra en Supabase el token pendiente con el token de sesión del usuario. */
fun registrarTokenPendiente(context: Context, accessToken: String) {
    val token = context.applicationContext.getSharedPreferences(PREFS_FCM, Context.MODE_PRIVATE)
        .getString(CLAVE_PENDIENTE, null) ?: return
    llamarRpcToken("registrar_token", token, accessToken)
}

/** Da de baja este dispositivo de los avisos (al cerrar sesión), para que no lleguen a quien ya no lo usa. */
fun borrarTokenRegistrado(context: Context, accessToken: String) {
    val token = context.applicationContext.getSharedPreferences(PREFS_FCM, Context.MODE_PRIVATE)
        .getString(CLAVE_PENDIENTE, null) ?: return
    llamarRpcToken("borrar_token", token, accessToken)
}
