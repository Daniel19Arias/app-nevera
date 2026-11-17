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

    override fun onNewToken(token: String) {
        guardarToken(token)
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

/** Registra el token en Supabase (tabla device_tokens). Si ya existe, lo ignora. */
fun guardarToken(token: String) {
    if (!BuildConfig.SUPABASE_URL.startsWith("https://") || BuildConfig.SUPABASE_KEY.isBlank()) return
    Thread {
        runCatching {
            val url = URL(BuildConfig.SUPABASE_URL.trimEnd('/') + "/rest/v1/rpc/registrar_token")
            val c = url.openConnection() as HttpURLConnection
            c.connectTimeout = 10000
            c.readTimeout = 10000
            c.requestMethod = "POST"
            c.setRequestProperty("apikey", BuildConfig.SUPABASE_KEY)
            // Las claves nuevas (sb_publishable_...) no son JWT: solo van en "apikey".
            if (BuildConfig.SUPABASE_KEY.startsWith("eyJ")) {
                c.setRequestProperty("Authorization", "Bearer " + BuildConfig.SUPABASE_KEY)
            }
            c.setRequestProperty("Content-Type", "application/json")
            c.doOutput = true
            c.outputStream.use { it.write(org.json.JSONObject().put("t", token).toString().toByteArray()) }
            val code = c.responseCode
            if (code !in 200..299) {
                if (BuildConfig.DEBUG) android.util.Log.w("FCM_TOKEN", "device_tokens HTTP $code")
            }
            c.disconnect()
        }.onFailure { if (BuildConfig.DEBUG) android.util.Log.w("FCM_TOKEN", "error") }
    }.start()
}
