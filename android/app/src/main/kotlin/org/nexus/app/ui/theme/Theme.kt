package org.nexus.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

enum class NexusTheme(val label: String) {
    Light("Light Blue & White"),
    Dark("Purple-Blue & Black"),
}

data class Palette(
    val background: Color,
    val surface: Color,
    val primary: Color,
    val accent: Color,
    val incoming: Color,
    val outgoing: Color,
    val text: Color,
    val muted: Color,
    val warn: Color,
    val warnSurface: Color,
)

val LightPalette = Palette(
    background = Color(0xFFF8FAFC),
    surface = Color(0xFFFFFFFF),
    // Of the two light primaries, only this one is dark enough for white text on it.
    primary = Color(0xFF2563EB),
    accent = Color(0xFF0EA5E9),
    incoming = Color(0xFFE0F2FE),
    outgoing = Color(0xFF2563EB),
    text = Color(0xFF0F172A),
    muted = Color(0xFF64748B),
    warn = Color(0xFF92400E),
    warnSurface = Color(0xFFFEF3C7),
)

val DarkPalette = Palette(
    background = Color(0xFF05050A),
    surface = Color(0xFF0F111D),
    primary = Color(0xFF6366F1),
    accent = Color(0xFF7C3AED),
    incoming = Color(0xFF181B2C),
    outgoing = Color(0xFF6366F1),
    text = Color(0xFFF8FAFC),
    muted = Color(0xFF94A3B8),
    warn = Color(0xFFFCD34D),
    warnSurface = Color(0xFF2B2412),
)

// Static on purpose: only the short theme animation ever changes it.
private val LocalPalette = staticCompositionLocalOf { LightPalette }

/** Colours Material has no slot for (bubbles, warnings). */
val palette: Palette
    @Composable get() = LocalPalette.current

@Composable
private fun animated(target: Palette): Palette {
    @Composable
    fun fade(color: Color) = animateColorAsState(color, tween(350), label = "theme").value
    return Palette(
        fade(target.background), fade(target.surface), fade(target.primary), fade(target.accent),
        fade(target.incoming), fade(target.outgoing), fade(target.text), fade(target.muted),
        fade(target.warn), fade(target.warnSurface),
    )
}

private val base = Typography()
private val NexusTypography = base.copy(
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = base.labelMedium.copy(letterSpacing = 0.1.sp),
)

@Composable
fun NexusTheme(theme: NexusTheme, content: @Composable () -> Unit) {
    val p = animated(if (theme == NexusTheme.Dark) DarkPalette else LightPalette)
    val scheme = (if (theme == NexusTheme.Dark) darkColorScheme() else lightColorScheme()).copy(
        primary = p.primary,
        onPrimary = Color.White,
        primaryContainer = p.incoming,
        onPrimaryContainer = p.text,
        secondary = p.accent,
        secondaryContainer = p.incoming,
        onSecondaryContainer = p.text,
        tertiary = p.accent,
        background = p.background,
        onBackground = p.text,
        surface = p.surface,
        onSurface = p.text,
        surfaceVariant = p.incoming,
        onSurfaceVariant = p.muted,
        surfaceContainerLowest = p.background,
        surfaceContainerLow = p.surface,
        surfaceContainer = p.surface,
        surfaceContainerHigh = p.surface,
        surfaceContainerHighest = p.incoming,
        outline = p.muted,
        outlineVariant = p.incoming,
    )
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, typography = NexusTypography, content = content)
    }
}
