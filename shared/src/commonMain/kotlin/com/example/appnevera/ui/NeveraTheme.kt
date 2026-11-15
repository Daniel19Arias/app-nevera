package com.example.appnevera.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Paleta del prototipo "Frescor". */
@Immutable
class PaletaNevera(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val brand: Color,
    val brandInk: Color,
    val soft: Color,
    val mint: Color,
    val danger: Color,
    val dangerSoft: Color,
    val warn: Color,
    val warnSoft: Color,
    val ok: Color,
    val okSoft: Color,
    val barDanger: Color,
    val barWarn: Color,
    val barOk: Color,
)

private val PaletaClara = PaletaNevera(
    bg = Color(0xFFEEF5F0), surface = Color(0xFFFFFFFF), surface2 = Color(0xFFF5FAF6),
    ink = Color(0xFF10281C), muted = Color(0xFF5A7266), line = Color(0xFFDAE7DF),
    brand = Color(0xFF0E8A5F), brandInk = Color(0xFFFFFFFF), soft = Color(0xFFD9F2E5),
    mint = Color(0xFF4CE0B3),
    danger = Color(0xFFC62F39), dangerSoft = Color(0xFFFDE6E7),
    warn = Color(0xFF8A5200), warnSoft = Color(0xFFFFF0D1),
    ok = Color(0xFF0B7550), okSoft = Color(0xFFD9F2E5),
    barDanger = Color(0xFFE5484D), barWarn = Color(0xFFF5A524), barOk = Color(0xFF1FB57F),
)

private val PaletaOscura = PaletaNevera(
    bg = Color(0xFF09120D), surface = Color(0xFF121F18), surface2 = Color(0xFF182A21),
    ink = Color(0xFFE7F4EC), muted = Color(0xFF8CA698), line = Color(0xFF21352B),
    brand = Color(0xFF3DD69B), brandInk = Color(0xFF06251A), soft = Color(0xFF173A2A),
    mint = Color(0xFF4CE0B3),
    danger = Color(0xFFFF8A8F), dangerSoft = Color(0xFF3A1A1D),
    warn = Color(0xFFFFC24D), warnSoft = Color(0xFF3A2B0E),
    ok = Color(0xFF3DD69B), okSoft = Color(0xFF173A2A),
    barDanger = Color(0xFFE5484D), barWarn = Color(0xFFF5A524), barOk = Color(0xFF1FB57F),
)

private val LocalPaleta = staticCompositionLocalOf { PaletaClara }

object Nevera {
    val colores: PaletaNevera
        @Composable
        @ReadOnlyComposable
        get() = LocalPaleta.current
}

@Composable
fun NeveraTheme(
    oscuro: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val p = if (oscuro) PaletaOscura else PaletaClara
    val esquema = if (oscuro) {
        darkColorScheme(
            primary = p.brand, onPrimary = p.brandInk, background = p.bg, onBackground = p.ink,
            surface = p.surface, onSurface = p.ink, surfaceVariant = p.surface2,
            onSurfaceVariant = p.muted, outline = p.line, error = p.danger,
        )
    } else {
        lightColorScheme(
            primary = p.brand, onPrimary = p.brandInk, background = p.bg, onBackground = p.ink,
            surface = p.surface, onSurface = p.ink, surfaceVariant = p.surface2,
            onSurfaceVariant = p.muted, outline = p.line, error = p.danger,
        )
    }
    CompositionLocalProvider(LocalPaleta provides p) {
        MaterialTheme(colorScheme = esquema, content = content)
    }
}
