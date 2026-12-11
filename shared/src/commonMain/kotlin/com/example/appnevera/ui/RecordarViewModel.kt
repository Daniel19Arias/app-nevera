package com.example.appnevera.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel

/**
 * Crea (una sola vez por [clave]) un ViewModel y lo conserva mientras la pantalla esté en uso.
 * En Android usa el almacén de ViewModels del sistema (sobrevive a giros de pantalla). En iOS no
 * se puede usar ese almacén (el Compose de iOS no lo ofrece con esta versión de lifecycle y la app
 * se cerraba al iniciar sesión), así que se guarda en la composición.
 */
@Composable
expect fun <T : ViewModel> rememberViewModel(clave: String = "", crear: () -> T): T
