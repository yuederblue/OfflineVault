package com.example.passwordmanager.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/*
 * 设计方向：老式保险柜。石墨灰的中性底色，只有一个黄铜色强调色。
 * 颜色只用在主操作、选中态和锁定页的拨盘上，其余界面保持中性。
 */

// 黄铜：深色模式下直接用，浅色模式下用更深的一档保证文字对比度
private val BrassDark = Color(0xFFC9A45C)
private val BrassLight = Color(0xFF8A6A2E)

/** 主题之外的几个角色：最弱的文字、细分隔线、拨盘底色 */
@Immutable
data class VaultPalette(
    val muted: Color,
    val hairline: Color,
    val dialFace: Color,
    val dialRim: Color,
    val isDark: Boolean
)

private val DarkPalette = VaultPalette(
    muted = Color(0xFF85858B),
    hairline = Color(0x1FEDEDED),
    dialFace = Color(0xFF1E1E20),
    dialRim = Color(0xFF2A2A2D),
    isDark = true
)

private val LightPalette = VaultPalette(
    muted = Color(0xFF737373),
    hairline = Color(0x1F171717),
    dialFace = Color(0xFFF4F4F5),
    dialRim = Color(0xFFE7E7E9),
    isDark = false
)

val LocalVaultPalette = staticCompositionLocalOf { DarkPalette }

/** 全局唯一的缓动曲线 */
val VaultEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private val DarkColors = darkColorScheme(
    primary = BrassDark,
    onPrimary = Color(0xFF1A1408),
    primaryContainer = Color(0xFF2B2519),
    onPrimaryContainer = Color(0xFFE9D6AE),
    inversePrimary = BrassLight,
    secondary = Color(0xFFA1A1A6),
    onSecondary = Color(0xFF141415),
    secondaryContainer = Color(0xFF232325),
    onSecondaryContainer = Color(0xFFEDEDED),
    tertiary = BrassDark,
    onTertiary = Color(0xFF1A1408),
    tertiaryContainer = Color(0xFF2B2519),
    onTertiaryContainer = Color(0xFFE9D6AE),
    background = Color(0xFF141415),
    onBackground = Color(0xFFEDEDED),
    surface = Color(0xFF141415),
    onSurface = Color(0xFFEDEDED),
    surfaceVariant = Color(0xFF232325),
    onSurfaceVariant = Color(0xFFA1A1A6),
    surfaceTint = Color.Transparent,
    inverseSurface = Color(0xFFEDEDED),
    inverseOnSurface = Color(0xFF141415),
    error = Color(0xFFE5484D),
    onError = Color.White,
    errorContainer = Color(0xFF3A1A1B),
    onErrorContainer = Color(0xFFFFB4B6),
    outline = Color(0xFF3A3A3D),
    outlineVariant = Color(0xFF2A2A2D),
    scrim = Color.Black,
    surfaceBright = Color(0xFF2A2A2D),
    surfaceDim = Color(0xFF0F0F10),
    surfaceContainerLowest = Color(0xFF0F0F10),
    surfaceContainerLow = Color(0xFF19191B),
    surfaceContainer = Color(0xFF1C1C1E),
    surfaceContainerHigh = Color(0xFF232325),
    surfaceContainerHighest = Color(0xFF2A2A2D)
)

private val LightColors = lightColorScheme(
    primary = BrassLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF3EBDA),
    onPrimaryContainer = Color(0xFF3D2E12),
    inversePrimary = BrassDark,
    secondary = Color(0xFF525252),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDEDEE),
    onSecondaryContainer = Color(0xFF171717),
    tertiary = BrassLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF3EBDA),
    onTertiaryContainer = Color(0xFF3D2E12),
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF171717),
    surface = Color(0xFFFAFAFA),
    onSurface = Color(0xFF171717),
    surfaceVariant = Color(0xFFF4F4F5),
    onSurfaceVariant = Color(0xFF525252),
    surfaceTint = Color.Transparent,
    inverseSurface = Color(0xFF232325),
    inverseOnSurface = Color(0xFFEDEDED),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFDECEC),
    onErrorContainer = Color(0xFF7F1D1D),
    outline = Color(0xFFD4D4D8),
    outlineVariant = Color(0xFFE7E7E9),
    scrim = Color.Black,
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFEDEDEE),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF7F7F8),
    surfaceContainerHigh = Color(0xFFF4F4F5),
    surfaceContainerHighest = Color(0xFFEDEDEE)
)

@Composable
fun OfflineVaultTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val palette = if (darkTheme) DarkPalette else LightPalette

    CompositionLocalProvider(LocalVaultPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}

/** 统一的输入框样式：细边框，聚焦时变成黄铜色 */
@Composable
fun vaultFieldColors(): TextFieldColors {
    val cs = MaterialTheme.colorScheme
    val palette = LocalVaultPalette.current
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = cs.primary,
        unfocusedBorderColor = cs.outline,
        focusedLabelColor = cs.primary,
        unfocusedLabelColor = cs.onSurfaceVariant,
        cursorColor = cs.primary,
        focusedLeadingIconColor = cs.onSurfaceVariant,
        unfocusedLeadingIconColor = palette.muted,
        focusedTrailingIconColor = cs.onSurfaceVariant,
        unfocusedTrailingIconColor = palette.muted,
        focusedPlaceholderColor = palette.muted,
        unfocusedPlaceholderColor = palette.muted,
        focusedContainerColor = cs.surfaceContainerLow,
        unfocusedContainerColor = cs.surfaceContainerLow
    )
}
