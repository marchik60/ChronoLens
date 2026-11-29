package com.chronolens.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Палитра «Тёплый архив и латунь»
val InkDarkBg = Color(0xFF121110)
val InkDarkSurface = Color(0xFF1D1B18)
val InkDarkCard = Color(0xFF272420)
val BrassGold = Color(0xFFE2B05E)
val BrassAmber = Color(0xFFC88A36)
val ParchmentLightText = Color(0xFFF3ECE1)
val MutedBronzeText = Color(0xFFA89E91)

val PaperLightBg = Color(0xFFF6F1E7)
val PaperLightSurface = Color(0xFFEDE4D3)
val PaperLightCard = Color(0xFFE4D8C3)
val DeepSepiaInk = Color(0xFF231D16)
val TerracottaBrass = Color(0xFF9E6222)

private val DarkArchiveColors = darkColorScheme(
    primary = BrassGold,
    onPrimary = Color(0xFF1A140B),
    secondary = BrassAmber,
    background = InkDarkBg,
    surface = InkDarkSurface,
    surfaceVariant = InkDarkCard,
    onBackground = ParchmentLightText,
    onSurface = ParchmentLightText,
    onSurfaceVariant = MutedBronzeText,
    outline = Color(0xFF474036)
)

private val LightArchiveColors = lightColorScheme(
    primary = TerracottaBrass,
    onPrimary = Color(0xFFFFFBF5),
    secondary = BrassAmber,
    background = PaperLightBg,
    surface = PaperLightSurface,
    surfaceVariant = PaperLightCard,
    onBackground = DeepSepiaInk,
    onSurface = DeepSepiaInk,
    onSurfaceVariant = Color(0xFF635749),
    outline = Color(0xFFC7B8A1)
)

@Composable
fun ChronoLensTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkArchiveColors else LightArchiveColors
    MaterialTheme(
        colorScheme = colors,
        content = content
    )
}
