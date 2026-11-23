package com.example.appnevera.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.appnevera.data.supabase.CredencialesInvalidasException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/** Pantalla de inicio de sesión. [onEntrar] lanza una excepción si el login falla. */
@Composable
fun LoginScreen(onEntrar: suspend (email: String, contrasena: String) -> Unit) {
    val c = Nevera.colores
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var contrasena by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var cargando by remember { mutableStateOf(false) }
    var verContrasena by remember { mutableStateOf(false) }
    val puedeEntrar = email.isNotBlank() && contrasena.isNotEmpty() && !cargando

    fun entrar() {
        if (!puedeEntrar) return
        cargando = true
        error = null
        scope.launch {
            try {
                onEntrar(email, contrasena)
            } catch (e: CancellationException) {
                throw e
            } catch (e: CredencialesInvalidasException) {
                error = "Email o contraseña incorrectos"
            } catch (e: Exception) {
                error = "No se pudo conectar. Revisa tu conexión"
            } finally {
                contrasena = ""
                cargando = false
            }
        }
    }

    Box(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().imePadding(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Mi nevera", color = c.ink, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            Text("Inicia sesión para ver tus alimentos", color = c.muted, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = contrasena,
                onValueChange = { contrasena = it },
                label = { Text("Contraseña") },
                singleLine = true,
                visualTransformation = if (verContrasena) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { entrar() }),
                trailingIcon = {
                    Text(
                        text = if (verContrasena) "Ocultar" else "Ver",
                        color = c.brand,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { verContrasena = !verContrasena }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )

            if (error != null) {
                Text(error!!, color = c.danger, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (puedeEntrar) c.brand else c.brand.copy(alpha = 0.4f))
                    .then(if (puedeEntrar) Modifier.clickable { entrar() } else Modifier)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (cargando) "Entrando…" else "Entrar",
                    color = c.brandInk,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
