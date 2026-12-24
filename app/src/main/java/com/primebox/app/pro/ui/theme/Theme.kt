package com.primebox.app.pro.ui.theme

import android.app.Activity
import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.primebox.app.pro.data.preferences.GlassStyle
import com.primebox.app.pro.data.preferences.PreferencesRepository
import com.primebox.app.pro.ui.util.findActivity
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

private val DarkColorScheme = darkColorScheme(
    primary = TextPrimary,
    onPrimary = Background,
    primaryContainer = SurfaceHigh,
    onPrimaryContainer = TextPrimary,
    secondary = TextPrimary,
    onSecondary = Background,
    secondaryContainer = SurfaceLow,
    onSecondaryContainer = TextPrimary,
    tertiary = Accent,
    background = Background,
    onBackground = TextPrimary,
    surface = SurfaceLow,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceMid,
    onSurfaceVariant = TextSecondary,
    outline = Outline,
    error = Error
)

fun androidx.compose.material3.ColorScheme.toAmoled(): androidx.compose.material3.ColorScheme {
    return this.copy(
        background = androidx.compose.ui.graphics.Color.Black,
        surface = androidx.compose.ui.graphics.Color.Black,
        surfaceVariant = androidx.compose.ui.graphics.Color(0xFF0A0A0A)
    )
}

@Composable
fun rememberReduceMotion(): Boolean = LocalReduceMotion.current

@Composable
fun EuthopiarTheme(
    amoled: Boolean? = null,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    val context = LocalContext.current

    val userReduceMotion by remember(context) {
        try {
            PreferencesRepository.getInstance(context.applicationContext).reduceMotion
        } catch (_: Exception) {
            flowOf(false)
        }
    }.collectAsState(initial = false)

    val systemReduceMotion = remember(context) {
        try {
            val durationScale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            val transitionScale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.TRANSITION_ANIMATION_SCALE,
                1f
            )
            durationScale == 0f || transitionScale == 0f
        } catch (_: Exception) {
            false
        }
    }

    val reduceMotion = userReduceMotion || systemReduceMotion

    val typographyScale by remember(context) {
        try {
            PreferencesRepository.getInstance(context.applicationContext)
                .typographyState
                .map { it.textScale to it.displayNormalizeEnabled }
        } catch (_: Exception) {
            flowOf(com.primebox.app.pro.data.preferences.AppTextScale.STANDARD to true)
        }
    }.collectAsState(initial = com.primebox.app.pro.data.preferences.AppTextScale.STANDARD to true)
    val appTextScale = typographyScale.first
    val normalizeDisplayScaling = typographyScale.second

    val preferenceAmoled by remember(context) {
        try {
            PreferencesRepository.getInstance(context.applicationContext).amoledMode
        } catch (_: Exception) {
            flowOf(true)
        }
    }.collectAsState(initial = true)

    val preferenceUiBlur by remember(context) {
        try {
            PreferencesRepository.getInstance(context.applicationContext).uiBlurEnabled
        } catch (_: Exception) {
            flowOf(true)
        }
    }.collectAsState(initial = true)

    val preferenceGlassStyle by remember(context) {
        try {
            PreferencesRepository.getInstance(context.applicationContext).glassStyle
        } catch (_: Exception) {
            flowOf(GlassStyle.LIQUID)
        }
    }.collectAsState(initial = GlassStyle.LIQUID)

    val isAmoled = amoled ?: preferenceAmoled
    val colorScheme = if (isAmoled) DarkColorScheme.toAmoled() else DarkColorScheme

    val surfaces = remember(isAmoled, preferenceUiBlur) {
        if (isAmoled) {
            AppSurfaces(
                scrim = androidx.compose.ui.graphics.Color(0xCC000000),
                glassTint = if (preferenceUiBlur) androidx.compose.ui.graphics.Color(0xA607080C) else androidx.compose.ui.graphics.Color(0xF0050507),
                outline = androidx.compose.ui.graphics.Color(0x33FFFFFF),
                isAmoled = true
            )
        } else {
            AppSurfaces(
                scrim = OverlayScrim,
                glassTint = if (preferenceUiBlur) GlassSurfaceNavbar else androidx.compose.ui.graphics.Color(0xEC101219),
                outline = Outline,
                isAmoled = false
            )
        }
    }

    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = false
                insetsController.isAppearanceLightNavigationBars = false
            }
        }
    }

    val windowDimensions = rememberWindowDimensions()

    val effectiveUiBlur = preferenceUiBlur && preferenceGlassStyle != com.primebox.app.pro.data.preferences.GlassStyle.DEFAULT
    // App text size: Compact / Standard / Large multiplies the system font scale so every
    // sp in the app follows the choice. Previously the factor was stored but never applied.
    val baseDensity = LocalDensity.current
    val appDensity = remember(baseDensity, appTextScale, normalizeDisplayScaling) {
        // "Normalize phone scaling" on: ignore the Android display size and use the app's own
        // text size only, so cards and pills stay the same across phones.
        val baseFontScale = if (normalizeDisplayScaling) 1f else baseDensity.fontScale
        Density(density = baseDensity.density, fontScale = baseFontScale * appTextScale.factor)
    }

    CompositionLocalProvider(
        LocalDensity provides appDensity,
        LocalReduceMotion provides reduceMotion,
        LocalAmoledMode provides isAmoled,
        LocalUiBlurEnabled provides effectiveUiBlur,
        LocalGlassStyle provides preferenceGlassStyle,
        LocalAppSurfaces provides surfaces
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AdaptiveTypography.getTypography(windowDimensions.isTV),
            shapes = AppShapes,
            content = content
        )
    }
}
