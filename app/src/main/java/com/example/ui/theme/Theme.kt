package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.model.AppThemePalette

data class ThemeSwatchColors(
    val topPrimary: Color,
    val bottomLeftContainer: Color,
    val bottomRightSecondary: Color
)

private val BlueLightScheme = lightColorScheme(
    primary = Color(0xFF1A73E8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3E3FD),
    onPrimaryContainer = Color(0xFF041E49),
    secondary = Color(0xFF475C7A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC2E7FF),
    onSecondaryContainer = Color(0xFF001D35),
    tertiary = Color(0xFF6B538C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFECDCFF),
    onTertiaryContainer = Color(0xFF250E44),
    background = Color(0xFFF6F8FC),
    onBackground = Color(0xFF1A1C1E),
    surface = Color(0xFFF6F8FC),
    onSurface = Color(0xFF1A1C1E),
    onSurfaceVariant = Color(0xFF44474E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F4FA),
    surfaceContainer = Color(0xFFE9EFF8),
    surfaceContainerHigh = Color(0xFFE1E8F3),
    surfaceContainerHighest = Color(0xFFD8E2EE),
    outline = Color(0xFF74777F),
    outlineVariant = Color(0xFFC4C6D0)
)

private val BlueDarkScheme = darkColorScheme(
    primary = Color(0xFFA8C7FA),
    onPrimary = Color(0xFF062E6F),
    primaryContainer = Color(0xFF0842A0),
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondary = Color(0xFFB3C7E6),
    onSecondary = Color(0xFF1D314B),
    secondaryContainer = Color(0xFF2D4663),
    onSecondaryContainer = Color(0xFFD3E3FD),
    tertiary = Color(0xFFD6BBFB),
    onTertiary = Color(0xFF3B255B),
    tertiaryContainer = Color(0xFF523C73),
    onTertiaryContainer = Color(0xFFECDCFF),
    background = Color(0xFF101318),
    onBackground = Color(0xFFE2E2E6),
    surface = Color(0xFF101318),
    onSurface = Color(0xFFE2E2E6),
    onSurfaceVariant = Color(0xFFC4C6D0),
    surfaceContainerLowest = Color(0xFF0B0E12),
    surfaceContainerLow = Color(0xFF171B21),
    surfaceContainer = Color(0xFF1C2128),
    surfaceContainerHigh = Color(0xFF262C35),
    surfaceContainerHighest = Color(0xFF313742),
    outline = Color(0xFF8E9199),
    outlineVariant = Color(0xFF44474E)
)

private val GreenLightScheme = lightColorScheme(
    primary = Color(0xFF188038),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC4EED0),
    onPrimaryContainer = Color(0xFF072711),
    secondary = Color(0xFF4F6354),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD2E8D5),
    onSecondaryContainer = Color(0xFF0D1F13),
    tertiary = Color(0xFF3A656E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFBEEAF5),
    onTertiaryContainer = Color(0xFF001F25),
    background = Color(0xFFF4F8F4),
    onBackground = Color(0xFF191C19),
    surface = Color(0xFFF4F8F4),
    onSurface = Color(0xFF191C19),
    onSurfaceVariant = Color(0xFF414941),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEEF4EE),
    surfaceContainer = Color(0xFFE6EEE7),
    surfaceContainerHigh = Color(0xFFDEE7DF),
    surfaceContainerHighest = Color(0xFFD5E0D7),
    outline = Color(0xFF717971),
    outlineVariant = Color(0xFFC1C9BF)
)

private val GreenDarkScheme = darkColorScheme(
    primary = Color(0xFF81C995),
    onPrimary = Color(0xFF003917),
    primaryContainer = Color(0xFF0F5223),
    onPrimaryContainer = Color(0xFFC4EED0),
    secondary = Color(0xFFB6CCB9),
    onSecondary = Color(0xFF223527),
    secondaryContainer = Color(0xFF384B3C),
    onSecondaryContainer = Color(0xFFD2E8D5),
    tertiary = Color(0xFFA2CED9),
    onTertiary = Color(0xFF01363F),
    tertiaryContainer = Color(0xFF204D56),
    onTertiaryContainer = Color(0xFFBEEAF5),
    background = Color(0xFF0F1410),
    onBackground = Color(0xFFE1E3DF),
    surface = Color(0xFF0F1410),
    onSurface = Color(0xFFE1E3DF),
    onSurfaceVariant = Color(0xFFC1C9BF),
    surfaceContainerLowest = Color(0xFF0A0F0B),
    surfaceContainerLow = Color(0xFF171C18),
    surfaceContainer = Color(0xFF1C221D),
    surfaceContainerHigh = Color(0xFF262D27),
    surfaceContainerHighest = Color(0xFF313932),
    outline = Color(0xFF8B938A),
    outlineVariant = Color(0xFF414941)
)

private val YellowLightScheme = lightColorScheme(
    primary = Color(0xFF8A6200),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFE59E),
    onPrimaryContainer = Color(0xFF2B1C00),
    secondary = Color(0xFF6B5D3E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF5E2BA),
    onSecondaryContainer = Color(0xFF241A04),
    tertiary = Color(0xFF4D6545),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCFEBC2),
    onTertiaryContainer = Color(0xFF0C2007),
    background = Color(0xFFFCF8EE),
    onBackground = Color(0xFF1F1B13),
    surface = Color(0xFFFCF8EE),
    onSurface = Color(0xFF1F1B13),
    onSurfaceVariant = Color(0xFF4E4638),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F1E6),
    surfaceContainer = Color(0xFFF0EAE0),
    surfaceContainerHigh = Color(0xFFE9E2D6),
    surfaceContainerHighest = Color(0xFFE2DACB),
    outline = Color(0xFF7F7666),
    outlineVariant = Color(0xFFD0C5B2)
)

private val YellowDarkScheme = darkColorScheme(
    primary = Color(0xFFFDD663),
    onPrimary = Color(0xFF473100),
    primaryContainer = Color(0xFF664800),
    onPrimaryContainer = Color(0xFFFFE59E),
    secondary = Color(0xFFD8C6A0),
    onSecondary = Color(0xFF3A2F15),
    secondaryContainer = Color(0xFF524529),
    onSecondaryContainer = Color(0xFFF5E2BA),
    tertiary = Color(0xFFB3CFA8),
    onTertiary = Color(0xFF20361A),
    tertiaryContainer = Color(0xFF364D2F),
    onTertiaryContainer = Color(0xFFCFEBC2),
    background = Color(0xFF16130C),
    onBackground = Color(0xFFEAE2D4),
    surface = Color(0xFF16130C),
    onSurface = Color(0xFFEAE2D4),
    onSurfaceVariant = Color(0xFFD0C5B2),
    surfaceContainerLowest = Color(0xFF110E08),
    surfaceContainerLow = Color(0xFF1E1A12),
    surfaceContainer = Color(0xFF231F16),
    surfaceContainerHigh = Color(0xFF2E291F),
    surfaceContainerHighest = Color(0xFF39342A),
    outline = Color(0xFF99907E),
    outlineVariant = Color(0xFF4E4638)
)

private val PinkLightScheme = lightColorScheme(
    primary = Color(0xFFC2185B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFD8E4),
    onPrimaryContainer = Color(0xFF3E001D),
    secondary = Color(0xFF755661),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFD9E4),
    onSecondaryContainer = Color(0xFF2B151E),
    tertiary = Color(0xFF7C5635),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDCC0),
    onTertiaryContainer = Color(0xFF2E1500),
    background = Color(0xFFFDF5F7),
    onBackground = Color(0xFF201A1C),
    surface = Color(0xFFFDF5F7),
    onSurface = Color(0xFF201A1C),
    onSurfaceVariant = Color(0xFF524347),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8EEF1),
    surfaceContainer = Color(0xFFF2E6EA),
    surfaceContainerHigh = Color(0xFFECDEE3),
    surfaceContainerHighest = Color(0xFFE5D5DA),
    outline = Color(0xFF847378),
    outlineVariant = Color(0xFFD5C2C7)
)

private val PinkDarkScheme = darkColorScheme(
    primary = Color(0xFFFF80AB),
    onPrimary = Color(0xFF5F002B),
    primaryContainer = Color(0xFF8C0E44),
    onPrimaryContainer = Color(0xFFFFD8E4),
    secondary = Color(0xFFE3BDC9),
    onSecondary = Color(0xFF422933),
    secondaryContainer = Color(0xFF5B3F49),
    onSecondaryContainer = Color(0xFFFFD9E4),
    tertiary = Color(0xFFEFBD94),
    onTertiary = Color(0xFF48290C),
    tertiaryContainer = Color(0xFF623F20),
    onTertiaryContainer = Color(0xFFFFDCC0),
    background = Color(0xFF171113),
    onBackground = Color(0xFFECE0E2),
    surface = Color(0xFF171113),
    onSurface = Color(0xFFECE0E2),
    onSurfaceVariant = Color(0xFFD5C2C7),
    surfaceContainerLowest = Color(0xFF120C0E),
    surfaceContainerLow = Color(0xFF20191B),
    surfaceContainer = Color(0xFF251E20),
    surfaceContainerHigh = Color(0xFF30272A),
    surfaceContainerHighest = Color(0xFF3B3235),
    outline = Color(0xFF9E8C91),
    outlineVariant = Color(0xFF524347)
)

private val PurpleLightScheme = lightColorScheme(
    primary = Color(0xFF6D4AFF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE8DEFF),
    onPrimaryContainer = Color(0xFF21005D),
    secondary = Color(0xFF625B71),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8DEF8),
    onSecondaryContainer = Color(0xFF1D192B),
    tertiary = Color(0xFF7D5260),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD8E4),
    onTertiaryContainer = Color(0xFF31111D),
    background = Color(0xFFF8F5FC),
    onBackground = Color(0xFF1D1B20),
    surface = Color(0xFFF8F5FC),
    onSurface = Color(0xFF1D1B20),
    onSurfaceVariant = Color(0xFF49454F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2EEF7),
    surfaceContainer = Color(0xFFECE6F2),
    surfaceContainerHigh = Color(0xFFE6DFEC),
    surfaceContainerHighest = Color(0xFFDFD7E6),
    outline = Color(0xFF79747E),
    outlineVariant = Color(0xFFCAC4D0)
)

private val PurpleDarkScheme = darkColorScheme(
    primary = Color(0xFFCBB9FF),
    onPrimary = Color(0xFF341895),
    primaryContainer = Color(0xFF4D2ECF),
    onPrimaryContainer = Color(0xFFE8DEFF),
    secondary = Color(0xFFCCC2DC),
    onSecondary = Color(0xFF332D41),
    secondaryContainer = Color(0xFF4A4458),
    onSecondaryContainer = Color(0xFFE8DEF8),
    tertiary = Color(0xFFEFB8C8),
    onTertiary = Color(0xFF492532),
    tertiaryContainer = Color(0xFF633B48),
    onTertiaryContainer = Color(0xFFFFD8E4),
    background = Color(0xFF141218),
    onBackground = Color(0xFFE6E0E9),
    surface = Color(0xFF141218),
    onSurface = Color(0xFFE6E0E9),
    onSurfaceVariant = Color(0xFFCAC4D0),
    surfaceContainerLowest = Color(0xFF0F0D13),
    surfaceContainerLow = Color(0xFF1C1A22),
    surfaceContainer = Color(0xFF211F27),
    surfaceContainerHigh = Color(0xFF2B2832),
    surfaceContainerHighest = Color(0xFF36333D),
    outline = Color(0xFF938F99),
    outlineVariant = Color(0xFF49454F)
)

private val TealLightScheme = lightColorScheme(
    primary = Color(0xFF00796B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBCEEE7),
    onPrimaryContainer = Color(0xFF00201C),
    secondary = Color(0xFF4A635F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCCE8E3),
    onSecondaryContainer = Color(0xFF05201C),
    tertiary = Color(0xFF456179),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCBE5FF),
    onTertiaryContainer = Color(0xFF001E30),
    background = Color(0xFFF3F8F7),
    onBackground = Color(0xFF191C1B),
    surface = Color(0xFFF3F8F7),
    onSurface = Color(0xFF191C1B),
    onSurfaceVariant = Color(0xFF3F4947),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEDF4F2),
    surfaceContainer = Color(0xFFE5EEEC),
    surfaceContainerHigh = Color(0xFFDDE7E5),
    surfaceContainerHighest = Color(0xFFD5E0DE),
    outline = Color(0xFF6F7977),
    outlineVariant = Color(0xFFBEC9C6)
)

private val TealDarkScheme = darkColorScheme(
    primary = Color(0xFF7FD5C9),
    onPrimary = Color(0xFF003731),
    primaryContainer = Color(0xFF005047),
    onPrimaryContainer = Color(0xFFBCEEE7),
    secondary = Color(0xFFB1CCC7),
    onSecondary = Color(0xFF1C3531),
    secondaryContainer = Color(0xFF334B47),
    onSecondaryContainer = Color(0xFFCCE8E3),
    tertiary = Color(0xFFACC9E6),
    onTertiary = Color(0xFF143349),
    tertiaryContainer = Color(0xFF2D4960),
    onTertiaryContainer = Color(0xFFCBE5FF),
    background = Color(0xFF0F1514),
    onBackground = Color(0xFFE0E3E2),
    surface = Color(0xFF0F1514),
    onSurface = Color(0xFFE0E3E2),
    onSurfaceVariant = Color(0xFFBEC9C6),
    surfaceContainerLowest = Color(0xFF0A0F0E),
    surfaceContainerLow = Color(0xFF171D1C),
    surfaceContainer = Color(0xFF1B2221),
    surfaceContainerHigh = Color(0xFF252D2C),
    surfaceContainerHighest = Color(0xFF303837),
    outline = Color(0xFF899390),
    outlineVariant = Color(0xFF3F4947)
)

private val OrangeLightScheme = lightColorScheme(
    primary = Color(0xFFC75B12),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDCC7),
    onPrimaryContainer = Color(0xFF351000),
    secondary = Color(0xFF765848),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDCC7),
    onSecondaryContainer = Color(0xFF2B160A),
    tertiary = Color(0xFF636032),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEAE5AA),
    onTertiaryContainer = Color(0xFF1E1C00),
    background = Color(0xFFFDF6F2),
    onBackground = Color(0xFF221A15),
    surface = Color(0xFFFDF6F2),
    onSurface = Color(0xFF221A15),
    onSurfaceVariant = Color(0xFF53443B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8EFE9),
    surfaceContainer = Color(0xFFF2E7E0),
    surfaceContainerHigh = Color(0xFFECE0D8),
    surfaceContainerHighest = Color(0xFFE5D8CE),
    outline = Color(0xFF857369),
    outlineVariant = Color(0xFFD7C2B6)
)

private val OrangeDarkScheme = darkColorScheme(
    primary = Color(0xFFFFB68B),
    onPrimary = Color(0xFF552100),
    primaryContainer = Color(0xFF7A3200),
    onPrimaryContainer = Color(0xFFFFDCC7),
    secondary = Color(0xFFE6BEAB),
    onSecondary = Color(0xFF432B1D),
    secondaryContainer = Color(0xFF5C4132),
    onSecondaryContainer = Color(0xFFFFDCC7),
    tertiary = Color(0xFFCDC990),
    onTertiary = Color(0xFF343208),
    tertiaryContainer = Color(0xFF4B481D),
    onTertiaryContainer = Color(0xFFEAE5AA),
    background = Color(0xFF18120E),
    onBackground = Color(0xFFEEE0D8),
    surface = Color(0xFF18120E),
    onSurface = Color(0xFFEEE0D8),
    onSurfaceVariant = Color(0xFFD7C2B6),
    surfaceContainerLowest = Color(0xFF130D0A),
    surfaceContainerLow = Color(0xFF211A15),
    surfaceContainer = Color(0xFF261E19),
    surfaceContainerHigh = Color(0xFF312823),
    surfaceContainerHighest = Color(0xFF3C332D),
    outline = Color(0xFF9F8D82),
    outlineVariant = Color(0xFF53443B)
)

private val SlateLightScheme = lightColorScheme(
    primary = Color(0xFF4A4D52),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE0E2E7),
    onPrimaryContainer = Color(0xFF1A1C1E),
    secondary = Color(0xFF5E6066),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE4E6EB),
    onSecondaryContainer = Color(0xFF1C1D20),
    tertiary = Color(0xFF6B655E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEBE5DE),
    onTertiaryContainer = Color(0xFF24201B),
    background = Color(0xFFF6F6F7),
    onBackground = Color(0xFF1A1B1D),
    surface = Color(0xFFF6F6F7),
    onSurface = Color(0xFF1A1B1D),
    onSurfaceVariant = Color(0xFF47494E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F1F2),
    surfaceContainer = Color(0xFFE9EAEC),
    surfaceContainerHigh = Color(0xFFE2E3E6),
    surfaceContainerHighest = Color(0xFFDADCDF),
    outline = Color(0xFF76787D),
    outlineVariant = Color(0xFFC6C8CD)
)

private val SlateDarkScheme = darkColorScheme(
    primary = Color(0xFFC9CCD1),
    onPrimary = Color(0xFF2C2F33),
    primaryContainer = Color(0xFF43464B),
    onPrimaryContainer = Color(0xFFE5E7EB),
    secondary = Color(0xFFC5C7CD),
    onSecondary = Color(0xFF2E3035),
    secondaryContainer = Color(0xFF44474C),
    onSecondaryContainer = Color(0xFFE1E3E8),
    tertiary = Color(0xFFD0C9C0),
    onTertiary = Color(0xFF36322C),
    tertiaryContainer = Color(0xFF4D4841),
    onTertiaryContainer = Color(0xFFECE5DC),
    background = Color(0xFF121315),
    onBackground = Color(0xFFE4E5E7),
    surface = Color(0xFF121315),
    onSurface = Color(0xFFE4E5E7),
    onSurfaceVariant = Color(0xFFC6C8CD),
    surfaceContainerLowest = Color(0xFF0D0E10),
    surfaceContainerLow = Color(0xFF1A1B1E),
    surfaceContainer = Color(0xFF1F2124),
    surfaceContainerHigh = Color(0xFF292B2F),
    surfaceContainerHighest = Color(0xFF34373B),
    outline = Color(0xFF909297),
    outlineVariant = Color(0xFF47494E)
)

fun resolvePaletteColorScheme(
    context: Context,
    palette: AppThemePalette,
    darkTheme: Boolean
): ColorScheme = when (palette) {
    AppThemePalette.DYNAMIC -> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            if (darkTheme) darkColorScheme() else lightColorScheme()
        }
    }
    AppThemePalette.BLUE -> if (darkTheme) BlueDarkScheme else BlueLightScheme
    AppThemePalette.GREEN -> if (darkTheme) GreenDarkScheme else GreenLightScheme
    AppThemePalette.YELLOW -> if (darkTheme) YellowDarkScheme else YellowLightScheme
    AppThemePalette.PINK -> if (darkTheme) PinkDarkScheme else PinkLightScheme
    AppThemePalette.PURPLE -> if (darkTheme) PurpleDarkScheme else PurpleLightScheme
    AppThemePalette.TEAL -> if (darkTheme) TealDarkScheme else TealLightScheme
    AppThemePalette.ORANGE -> if (darkTheme) OrangeDarkScheme else OrangeLightScheme
    AppThemePalette.SLATE -> if (darkTheme) SlateDarkScheme else SlateLightScheme
}

fun resolveThemeSwatchColors(
    context: Context,
    palette: AppThemePalette,
    darkTheme: Boolean
): ThemeSwatchColors {
    val scheme = resolvePaletteColorScheme(context, palette, darkTheme)
    return ThemeSwatchColors(
        topPrimary = scheme.primary,
        bottomLeftContainer = scheme.primaryContainer,
        bottomRightSecondary = scheme.secondaryContainer
    )
}

@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    palette: AppThemePalette = AppThemePalette.DYNAMIC,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val resolvedPalette = if (!dynamicColor && palette == AppThemePalette.DYNAMIC) {
        AppThemePalette.BLUE
    } else {
        palette
    }
    val colorScheme = resolvePaletteColorScheme(
        context = context,
        palette = resolvedPalette,
        darkTheme = darkTheme
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DashboardTypography,
        content = content
    )
}

@Composable
fun DashBoardTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    palette: AppThemePalette = AppThemePalette.DYNAMIC,
    content: @Composable () -> Unit
) {
    AppTheme(
        darkTheme = darkTheme,
        dynamicColor = dynamicColor,
        palette = palette,
        content = content
    )
}
