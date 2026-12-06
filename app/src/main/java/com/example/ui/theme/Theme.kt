package com.example.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val CineDarkColorScheme = darkColorScheme(
    primary = CinePrimary,
    onPrimary = CineOnPrimary,
    primaryContainer = CinePrimaryDark,
    onPrimaryContainer = CineOnPrimary,
    secondary = CineGold,
    onSecondary = CineBackground,
    background = CineBackground,
    onBackground = CineTextPrimary,
    surface = CineSurface,
    onSurface = CineTextPrimary,
    surfaceVariant = CineSurfaceVariant,
    onSurfaceVariant = CineTextSecondary,
    outline = CineOverlay13,
    outlineVariant = CineOverlay8,
    error = CineRed,
    onError = CineOnPrimary
)

private val CineShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Immutable
data class CineDheuLayoutConfig(
    val isTv: Boolean = false,
    val isExpandedWidth: Boolean = false,
    val gridColumns: Int = 3,
    val screenHorizontalPadding: Dp = 16.dp,
    val posterWidth: Dp = 122.dp,
    val posterHeight: Dp = 183.dp
)

val LocalCineLayoutConfig = staticCompositionLocalOf { CineDheuLayoutConfig() }

private fun isRunningOnTv(context: Context): Boolean {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    return uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
}

@Composable
fun CineDheuTheme(
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isTv = isRunningOnTv(context)
    val screenWidthDp = configuration.screenWidthDp
    val isExpanded = screenWidthDp >= 840
    val isMedium = screenWidthDp >= 600
    val layoutConfig = CineDheuLayoutConfig(
        isTv = isTv,
        isExpandedWidth = isExpanded || isTv,
        gridColumns = when {
            isTv -> 6
            isExpanded -> 5
            isMedium -> 4
            else -> 3
        },
        screenHorizontalPadding = if (isExpanded || isTv) 24.dp else 16.dp,
        posterWidth = if (isTv) 156.dp else 124.dp,
        posterHeight = if (isTv) 234.dp else 186.dp
    )

    CompositionLocalProvider(LocalCineLayoutConfig provides layoutConfig) {
        MaterialTheme(
            colorScheme = CineDarkColorScheme,
            typography = CineTypography,
            shapes = CineShapes,
            content = content
        )
    }
}
