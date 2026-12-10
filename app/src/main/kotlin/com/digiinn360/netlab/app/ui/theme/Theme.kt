package com.digiinn360.netlab.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// Roles: primary = radar blue (data, selection, controls), tertiary = DigiInn360 signal red
// (brand mark, primary run action accents). Red never encodes "good" data; error stays its own red.
private val DarkColorScheme =
    darkColorScheme(
        primary = DarkSecondary,
        onPrimary = DarkOnSecondary,
        primaryContainer = DarkSecondaryContainer,
        onPrimaryContainer = DarkOnSecondaryContainer,
        inversePrimary = LightSecondary,
        secondary = DarkTertiary,
        onSecondary = DarkOnTertiary,
        secondaryContainer = DarkTertiaryContainer,
        onSecondaryContainer = DarkOnTertiaryContainer,
        tertiary = DarkTeal,
        onTertiary = DarkOnTeal,
        tertiaryContainer = DarkTealContainer,
        onTertiaryContainer = DarkOnTealContainer,
        background = DarkGround,
        onBackground = DarkInk,
        surface = DarkGround,
        onSurface = DarkInk,
        surfaceVariant = DarkSurfaceHigh,
        onSurfaceVariant = DarkMuted,
        surfaceTint = DarkSecondary,
        surfaceDim = DarkGround,
        surfaceBright = DarkSurfaceHighest,
        surfaceContainerLowest = DarkGround,
        surfaceContainerLow = DarkSurfaceLow,
        surfaceContainer = DarkSurfaceContainer,
        surfaceContainerHigh = DarkSurfaceHigh,
        surfaceContainerHighest = DarkSurfaceHighest,
        outline = DarkLine,
        outlineVariant = DarkLineVariant,
        error = DarkError,
        onError = DarkOnError,
        errorContainer = DarkErrorContainer,
        onErrorContainer = DarkOnErrorContainer,
        inverseSurface = DarkInk,
        inverseOnSurface = DarkSurface,
        scrim = BrandNavyGround,
    )

private val LightColorScheme =
    lightColorScheme(
        primary = LightSecondary,
        onPrimary = LightOnSecondary,
        primaryContainer = LightSecondaryContainer,
        onPrimaryContainer = LightOnSecondaryContainer,
        inversePrimary = DarkSecondary,
        secondary = LightTertiary,
        onSecondary = LightOnTertiary,
        secondaryContainer = LightTertiaryContainer,
        onSecondaryContainer = LightOnTertiaryContainer,
        tertiary = LightTeal,
        onTertiary = LightOnTeal,
        tertiaryContainer = LightTealContainer,
        onTertiaryContainer = LightOnTealContainer,
        background = LightGround,
        onBackground = LightInk,
        surface = LightSurface,
        onSurface = LightInk,
        surfaceVariant = LightSurfaceHigh,
        onSurfaceVariant = LightMuted,
        surfaceTint = LightSecondary,
        surfaceDim = LightSurfaceHighest,
        surfaceBright = LightSurfaceLowest,
        surfaceContainerLowest = LightSurfaceLowest,
        surfaceContainerLow = LightSurfaceLow,
        surfaceContainer = LightSurfaceContainer,
        surfaceContainerHigh = LightSurfaceHigh,
        surfaceContainerHighest = LightSurfaceHighest,
        outline = LightLine,
        outlineVariant = LightLineVariant,
        error = LightError,
        onError = LightOnError,
        errorContainer = LightErrorContainer,
        onErrorContainer = LightOnErrorContainer,
        inverseSurface = LightInk,
        inverseOnSurface = LightSurfaceLowest,
    )

@Composable
fun NetLabTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    pureBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme =
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }

            darkTheme -> {
                DarkColorScheme
            }

            else -> {
                LightColorScheme
            }
        }.let { scheme ->
            if (darkTheme && pureBlack) {
                scheme.copy(
                    background = OledBlack,
                    surface = OledBlack,
                    surfaceContainerLowest = OledBlack,
                    surfaceContainerLow = OledContainerLow,
                    surfaceContainer = OledContainer,
                    surfaceContainerHigh = OledContainerHigh,
                    surfaceContainerHighest = OledContainerHighest,
                )
            } else {
                scheme
            }
        }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            // Set explicitly: the activities go edge-to-edge via
            // WindowCompat.setDecorFitsSystemWindows(), which does not manage bar icon colours.
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalBrandAccent provides if (darkTheme) DarkPrimary else LightPrimary) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content,
        )
    }
}

/** DigiInn360 signal red for this theme. */
val LocalBrandAccent = staticCompositionLocalOf { DarkPrimary }

/** DigiInn360 signal red: the radar sweep, bearings, kicker and mark. Never a status colour. */
val MaterialTheme.brandAccent: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalBrandAccent.current
