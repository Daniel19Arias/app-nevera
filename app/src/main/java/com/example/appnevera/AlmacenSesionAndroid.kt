package com.example.appnevera

import android.content.Context
import com.example.appnevera.data.supabase.AlmacenSesion
import com.example.appnevera.data.supabase.SesionUsuario

/** Guarda la sesión en preferencias privadas de la app (sin backup, ver AndroidManifest). */
class AlmacenSesionAndroid(context: Context) : AlmacenSesion {
    private val prefs = context.applicationContext.getSharedPreferences("sesion", Context.MODE_PRIVATE)

    override fun leer(): SesionUsuario? {
        val acceso = prefs.getString("acceso", null) ?: return null
        val refresco = prefs.getString("refresco", null) ?: return null
        return SesionUsuario(acceso, refresco, prefs.getLong("expira", 0L), prefs.getString("email", "") ?: "")
    }

    override fun guardar(sesion: SesionUsuario) {
        prefs.edit()
            .putString("acceso", sesion.accessToken)
            .putString("refresco", sesion.refreshToken)
            .putLong("expira", sesion.expiraEn)
            .putString("email", sesion.email)
            .apply()
    }

    override fun borrar() {
        prefs.edit().clear().apply()
    }
}
