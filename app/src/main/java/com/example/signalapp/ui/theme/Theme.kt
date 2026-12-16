package com.example.signalapp.ui.theme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SignalColorScheme = darkColorScheme(
    primary = SignalPink,
    onPrimary = SignalBackground,
    secondary = SignalMagenta,
    onSecondary = SignalWhite,
    tertiary = SignalGreen,
    background = SignalBackground,
    onBackground = SignalWhite,
    surface = SignalSurface,
    onSurface = SignalWhite,
    surfaceVariant = SignalSurfaceVariant,
    onSurfaceVariant = SignalTextSecondary,
    error = SignalRed,
    onError = SignalWhite
)

@Composable
fun SIGNALAPPTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SignalColorScheme,
        typography = Typography,
        content = content
    )
}
