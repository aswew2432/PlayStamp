package com.playstamp.rootinstaller.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.playstamp.rootinstaller.data.ThemeMode

// Fallback palette used on Android 11 and below, or when dynamic color is turned off.
private val FallbackLight = lightColorScheme(
    primary = Color(0xFF3F6A4E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC1EED2),
    onPrimaryContainer = Color(0xFF0C2415),
    secondary = Color(0xFF4F6354),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD2E8D5),
    onSecondaryContainer = Color(0xFF0D1F12),
    tertiary = Color(0xFF3A6473),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFBEEAFB),
    onTertiaryContainer = Color(0xFF001F29),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF5FBF3),
    onBackground = Color(0xFF171D19),
    surface = Color(0xFFF5FBF3),
    onSurface = Color(0xFF171D19),
    surfaceVariant = Color(0xFFDCE5DB),
    onSurfaceVariant = Color(0xFF414941),
    outline = Color(0xFF717971),
)

private val FallbackDark = darkColorScheme(
    primary = Color(0xFFA5D2B6),
    onPrimary = Color(0xFF113723),
    primaryContainer = Color(0xFF284E38),
    onPrimaryContainer = Color(0xFFC1EED2),
    secondary = Color(0xFFB6CCBA),
    onSecondary = Color(0xFF223527),
    secondaryContainer = Color(0xFF384B3D),
    onSecondaryContainer = Color(0xFFD2E8D5),
    tertiary = Color(0xFFA2CEDF),
    onTertiary = Color(0xFF033547),
    tertiaryContainer = Color(0xFF1B4C5C),
    onTertiaryContainer = Color(0xFFBEEAFB),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0F1511),
    onBackground = Color(0xFFDEE4DC),
    surface = Color(0xFF0F1511),
    onSurface = Color(0xFFDEE4DC),
    surfaceVariant = Color(0xFF414941),
    onSurfaceVariant = Color(0xFFC1C9BF),
    outline = Color(0xFF8B938A),
)

@Composable
fun RootInstallerTheme(
    themeMode: ThemeMode,
    amoled: Boolean,
    dynamicColor: Boolean,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current

    val base = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> FallbackDark
        else -> FallbackLight
    }

    val colorScheme = if (darkTheme && amoled) {
        base.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0A0A0A),
        )
    } else {
        base
    }

    MaterialTheme(colorScheme = colorScheme, content = content)
}
