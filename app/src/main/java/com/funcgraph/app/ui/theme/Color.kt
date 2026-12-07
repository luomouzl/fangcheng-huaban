package com.funcgraph.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val Grape = Color(0xFF7C5CFF)
val Mint = Color(0xFF2EC4A0)
val Pink = Color(0xFFFF7A9C)
val Sky = Color(0xFF4DA8FF)
val Lemon = Color(0xFFFFC94D)

private val NightGrape = Color(0xFFA08BFF)
private val NightMint = Color(0xFF5FE0BE)
private val NightPink = Color(0xFFFF9DB6)
private val NightSky = Color(0xFF7CC0FF)
private val NightLemon = Color(0xFFFFD777)

internal val LightColors = lightColorScheme(
    primary = Grape, onPrimary = Color.White, primaryContainer = Color(0xFFE8E0FF),
    onPrimaryContainer = Color(0xFF30206F),
    secondary = Mint, onSecondary = Color(0xFF082F25), secondaryContainer = Color(0xFFDBF8EF),
    onSecondaryContainer = Color(0xFF116451),
    tertiary = Pink, onTertiary = Color(0xFF461426), tertiaryContainer = Color(0xFFFFE0E9),
    onTertiaryContainer = Color(0xFF812F47),
    background = Color(0xFFF7F5FF), onBackground = Color(0xFF1E1B33),
    surface = Color.White, onSurface = Color(0xFF1E1B33),
    surfaceVariant = Color(0xFFEEEAFE), onSurfaceVariant = Color(0xFF6E6A86),
    surfaceContainer = Color(0xFFF2EEFF), surfaceContainerLow = Color(0xFFF9F7FF)
)
internal val DarkColors = darkColorScheme(
    primary = NightGrape, onPrimary = Color(0xFF22134E), primaryContainer = Color(0xFF3B2C65),
    onPrimaryContainer = Color(0xFFF0E9FF),
    secondary = NightMint, onSecondary = Color(0xFF092F25), secondaryContainer = Color(0xFF1C433B),
    onSecondaryContainer = NightMint,
    tertiary = NightPink, onTertiary = Color(0xFF491426), tertiaryContainer = Color(0xFF502D3D),
    onTertiaryContainer = NightPink,
    background = Color(0xFF12111C), onBackground = Color(0xFFEDEBFA),
    surface = Color(0xFF1C1A2B), onSurface = Color(0xFFEDEBFA),
    surfaceVariant = Color(0xFF262338), onSurfaceVariant = Color(0xFFA6A2BF),
    surfaceContainer = Color(0xFF221F33), surfaceContainerLow = Color(0xFF181624)
)

internal val LocalDarkTheme = staticCompositionLocalOf { false }
val isGraphDark: Boolean @Composable get() = LocalDarkTheme.current
private val lightCurves = listOf(Grape, Pink, Mint, Sky, Lemon)
private val darkCurves = listOf(NightGrape, NightPink, NightMint, NightSky, NightLemon)
val curveColors: List<Color> @Composable get() = if (isGraphDark) darkCurves else lightCurves
