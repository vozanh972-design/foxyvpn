package com.example.foxy.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp

object FoxyColors {
    val Bg = Color(0xFF0B0B0D)
    val Surface = Color(0xFF121216)
    val SurfaceElevated = Color(0xFF18181E)
    val Border = Color(0xFF26262F)
    val BorderActive = Color(0xFFFF6B1A)
    val Orange = Color(0xFFFF6B1A)
    val OrangeBright = Color(0xFFFF8C42)
    val OrangeTint = Color(0x24FF6B1A)
    val Ink = Color(0xFFF4F4F6)
    val Muted = Color(0xFF7E7E8C)
    val Danger = Color(0xFFEF4444)
    val Success = Color(0xFF22C55E)

    // Compatibility aliases
    val Violet = Bg
    val Violet2 = Orange
    val VioletDeep = Surface
    val Glow = OrangeBright
    val Sun = OrangeBright
    val Mint = Orange
    val Sheet = Bg
    val Line = Border
    val PingChip = SurfaceElevated
    val Glass = Color(0x18FFFFFF)
    val DotOff = Danger
    val DotOn = Orange
}

object VeilColors {
    val Background = Color(0xFF0B0B0D)
    val HeaderTint = Color(0xFF18181E)
    val Ink = Color(0xFFF4F4F6)
    val Muted = Color(0xFF7E7E8C)
    val Accent = Color(0xFFFF6B1A)
    val AccentText = Color(0xFFFF8C42)
    val AccentTint = Color(0x24FF6B1A)
    val StatDownload = Color(0xFF121216)
    val StatUpload = Color(0xFF18181E)
    val NavBar = Color(0xFF0E0E12)
    val NavInactive = Color(0xFF6B6B78)
    val Border = Color(0xFF26262F)
    val SignalOn = Color(0xFFFF6B1A)
    val SignalOff = Color(0xFF2A2A34)
}

@Composable
fun FoxyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = FoxyColors.Orange,
            onPrimary = Color(0xFF0B0B0D),
            background = FoxyColors.Bg,
            onBackground = FoxyColors.Ink,
            surface = FoxyColors.Surface,
            onSurface = FoxyColors.Ink,
        ),
        content = content,
    )
}

@Composable
fun VeilTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = VeilColors.Accent,
            onPrimary = Color(0xFF0B0B0D),
            background = VeilColors.Background,
            onBackground = VeilColors.Ink,
            surface = VeilColors.StatDownload,
            onSurface = VeilColors.Ink,
        ),
        typography = Typography(
            bodyLarge = TextStyle(fontFamily = FontFamily.Default, fontSize = 15.sp, lineHeight = 21.sp),
        ),
        content = content,
    )
}
