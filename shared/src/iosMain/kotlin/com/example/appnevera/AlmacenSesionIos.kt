package com.example.appnevera

import com.example.appnevera.data.supabase.AlmacenSesion
import com.example.appnevera.data.supabase.SesionUsuario
import platform.Foundation.NSUserDefaults

/** Sesión en NSUserDefaults. Pendiente: pasarla al Keychain para más protección. */
class AlmacenSesionIos : AlmacenSesion {
    private val d = NSUserDefaults.standardUserDefaults

    override fun leer(): SesionUsuario? {
        val acceso = d.stringForKey("sesion.acceso") ?: return null
        val refresco = d.stringForKey("sesion.refresco") ?: return null
        return SesionUsuario(acceso, refresco, d.integerForKey("sesion.expira"), d.stringForKey("sesion.email") ?: "")
    }

    override fun guardar(sesion: SesionUsuario) {
        d.setObject(sesion.accessToken, "sesion.acceso")
        d.setObject(sesion.refreshToken, "sesion.refresco")
        d.setInteger(sesion.expiraEn, "sesion.expira")
        d.setObject(sesion.email, "sesion.email")
    }

    override fun borrar() {
        listOf("acceso", "refresco", "expira", "email").forEach { d.removeObjectForKey("sesion.$it") }
    }
}
