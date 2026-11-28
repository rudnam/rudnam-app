package com.rudnam.app.core.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LightColorScheme = lightColorScheme(
    primary = RudnamPrimaryLight,
    onPrimary = RudnamOnPrimaryLight,
    primaryContainer = RudnamPrimaryContainerLight,
    onPrimaryContainer = RudnamOnPrimaryContainerLight,
    secondary = RudnamSecondaryLight,
    onSecondary = RudnamOnSecondaryLight,
    secondaryContainer = RudnamSecondaryContainerLight,
    onSecondaryContainer = RudnamOnSecondaryContainerLight,
    tertiary = RudnamTertiaryLight,
    onTertiary = RudnamOnTertiaryLight,
    tertiaryContainer = RudnamTertiaryContainerLight,
    onTertiaryContainer = RudnamOnTertiaryContainerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = RudnamPrimaryDark,
    onPrimary = RudnamOnPrimaryDark,
    primaryContainer = RudnamPrimaryContainerDark,
    onPrimaryContainer = RudnamOnPrimaryContainerDark,
    secondary = RudnamSecondaryDark,
    onSecondary = RudnamOnSecondaryDark,
    secondaryContainer = RudnamSecondaryContainerDark,
    onSecondaryContainer = RudnamOnSecondaryContainerDark,
    tertiary = RudnamTertiaryDark,
    onTertiary = RudnamOnTertiaryDark,
    tertiaryContainer = RudnamTertiaryContainerDark,
    onTertiaryContainer = RudnamOnTertiaryContainerDark
)

@Composable
fun RudnamTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = RudnamTypography,
        content = content
    )
}
