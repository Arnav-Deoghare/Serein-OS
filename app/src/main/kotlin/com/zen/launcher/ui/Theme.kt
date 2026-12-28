package com.zen.launcher.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.zen.launcher.data.Palette
import com.zen.launcher.data.Pattern
import com.zen.launcher.data.ZenTheme

data class ZenColors(
    val bg: Color,
    val surface: Color,
    val text: Color,
    /** Secondary text. Keeps at least 4.5:1 contrast on [bg] and [surface]. */
    val muted: Color,
    val divider: Color,
    val isLight: Boolean
)

fun Palette.colors(): ZenColors = when (this) {
    Palette.BLACK -> darkColors(bg = Color.Black, surface = Color(0xFF161616))
    Palette.CHARCOAL -> darkColors(bg = Color(0xFF1C1C1E), surface = Color(0xFF2A2A2D))
    Palette.WARM -> ZenColors(
        bg = Color(0xFFF5F0E8),
        surface = Color(0xFFFBF8F3),
        text = Color(0xFF1A1A1A),
        muted = Color(0xFF5F5B55),
        divider = Color(0xFF1A1A1A).copy(alpha = 0.14f),
        isLight = true
    )
}

private fun darkColors(bg: Color, surface: Color) = ZenColors(
    bg = bg,
    surface = surface,
    text = Color.White,
    muted = Color(0xFFA6A6A6),
    divider = Color.White.copy(alpha = 0.14f),
    isLight = false
)

val LocalZenColors = staticCompositionLocalOf { Palette.BLACK.colors() }

@Composable
fun ZenMaterialTheme(palette: Palette, content: @Composable () -> Unit) {
    val c = palette.colors()
    val base = if (c.isLight) lightColorScheme() else darkColorScheme()
    MaterialTheme(
        colorScheme = base.copy(
            primary = c.text,
            onPrimary = c.bg,
            background = c.bg,
            onBackground = c.text,
            surface = c.surface,
            onSurface = c.text,
            surfaceTint = c.surface,
            outline = c.muted
        )
    ) {
        CompositionLocalProvider(LocalZenColors provides c, content = content)
    }
}

fun Modifier.zenBackground(theme: ZenTheme): Modifier = drawWithCache {
    val colors = theme.palette.colors()
    val light = colors.isLight
    val spacing = (if (theme.pattern == Pattern.GRID) 32.dp else 24.dp).toPx()
    val ink = if (light) Color.Black else Color.White
    val points = mutableListOf<Offset>()
    when (theme.pattern) {
        Pattern.PLAIN -> Unit
        Pattern.GRID -> {
            var x = spacing / 2
            while (x <= size.width) {
                points += Offset(x, 0f)
                points += Offset(x, size.height)
                x += spacing
            }
            var y = spacing / 2
            while (y <= size.height) {
                points += Offset(0f, y)
                points += Offset(size.width, y)
                y += spacing
            }
        }
        Pattern.DOTS -> {
            var x = spacing / 2
            while (x <= size.width) {
                var y = spacing / 2
                while (y <= size.height) {
                    points += Offset(x, y)
                    y += spacing
                }
                x += spacing
            }
        }
    }
    onDrawBehind {
        drawRect(colors.bg)
        when (theme.pattern) {
            Pattern.PLAIN -> Unit
            Pattern.GRID -> drawPoints(
                points, PointMode.Lines, ink.copy(alpha = if (light) 0.08f else 0.06f), 1f
            )
            Pattern.DOTS -> drawPoints(
                points, PointMode.Points, ink.copy(alpha = 0.18f), 1.5.dp.toPx(), StrokeCap.Round
            )
        }
    }
}
