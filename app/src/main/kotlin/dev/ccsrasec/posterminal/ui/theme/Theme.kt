package dev.ccsrasec.posterminal.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Navy = Color(0xFF0B3D5C)
private val Teal = Color(0xFF1B998B)
private val Approved = Color(0xFF1E7D32)
private val Declined = Color(0xFFB3261E)

private val LightColors =
    lightColorScheme(
        primary = Navy,
        secondary = Teal,
        error = Declined,
        tertiary = Approved,
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFF8CC8EA),
        secondary = Color(0xFF7FD8CC),
        error = Color(0xFFF2B8B5),
        tertiary = Color(0xFF8FD694),
    )

@Composable
fun PosTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}
