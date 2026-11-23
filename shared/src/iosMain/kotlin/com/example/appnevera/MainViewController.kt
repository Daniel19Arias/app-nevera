package com.example.appnevera

import androidx.compose.ui.window.ComposeUIViewController
import com.example.appnevera.data.supabase.SupabaseConfig
import com.example.appnevera.ui.App
import platform.Foundation.NSBundle

/** Punto de entrada de iOS: lee SUPABASE_URL / SUPABASE_KEY del Info.plist. */
fun MainViewController() = ComposeUIViewController {
    fun clave(nombre: String) = NSBundle.mainBundle.objectForInfoDictionaryKey(nombre) as? String ?: ""
    App(
        SupabaseConfig.desdeCampos(clave("SUPABASE_URL"), clave("SUPABASE_KEY")),
        AlmacenSesionIos(),
        preferencias = AlmacenPreferenciasIos(),
    )
}
