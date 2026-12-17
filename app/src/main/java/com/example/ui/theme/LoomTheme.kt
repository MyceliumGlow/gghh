package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.local.AppThemeId

data class LoomExtras(
    val userBubble: Color,
    val botBubble: Color,
    val thoughtBg: Color,
    val italicText: Color,
    val dialogueText: Color,
    val subtleBorder: Color,
    val isDark: Boolean
)

val LocalLoomExtras = staticCompositionLocalOf {
    LoomExtras(
        userBubble = Color(0xFF2B224A),
        botBubble = Color(0xFF181825),
        thoughtBg = Color(0xFF13121C),
        italicText = Color(0xFFA7A2C2),
        dialogueText = Color(0xFFF3EFFC),
        subtleBorder = Color(0xFF2A293B),
        isDark = true
    )
}

@Composable
fun LoomTheme(
    themeId: AppThemeId,
    content: @Composable () -> Unit
) {
    val palette = when (themeId) {
        AppThemeId.MIDNIGHT_VELVET -> PaletteSpec(
            bg = Color(0xFF0E0D15),
            surface = Color(0xFF171622),
            surfaceVariant = Color(0xFF211F31),
            primary = Color(0xFFA78BFA),
            onPrimary = Color(0xFF140D2A),
            secondary = Color(0xFFC084FC),
            onBg = Color(0xFFEEEAF8),
            onSurfaceMuted = Color(0xFF9E99B5),
            userBubble = Color(0xFF2B224B),
            botBubble = Color(0xFF181724),
            thoughtBg = Color(0xFF13121D),
            italicText = Color(0xFFA7A0C4),
            dialogueText = Color(0xFFF5F2FF),
            border = Color(0xFF2C2A3F),
            isDark = true
        )
        AppThemeId.OBSIDIAN_OLED -> PaletteSpec(
            bg = Color(0xFF000000),
            surface = Color(0xFF0E0E13),
            surfaceVariant = Color(0xFF191922),
            primary = Color(0xFF7DD3FC),
            onPrimary = Color(0xFF051C28),
            secondary = Color(0xFF93C5FD),
            onBg = Color(0xFFF1F5F9),
            onSurfaceMuted = Color(0xFF94A3B8),
            userBubble = Color(0xFF142A3D),
            botBubble = Color(0xFF0F1016),
            thoughtBg = Color(0xFF090A0E),
            italicText = Color(0xFF94A3B8),
            dialogueText = Color(0xFFF8FAFC),
            border = Color(0xFF232531),
            isDark = true
        )
        AppThemeId.CRIMSON_NOIR -> PaletteSpec(
            bg = Color(0xFF120B0E),
            surface = Color(0xFF1C1317),
            surfaceVariant = Color(0xFF2A1B22),
            primary = Color(0xFFFB7185),
            onPrimary = Color(0xFF2C0810),
            secondary = Color(0xFFF472B6),
            onBg = Color(0xFFF8ECEF),
            onSurfaceMuted = Color(0xFFB398A1),
            userBubble = Color(0xFF3E1C28),
            botBubble = Color(0xFF1D1418),
            thoughtBg = Color(0xFF150E12),
            italicText = Color(0xFFC29CA8),
            dialogueText = Color(0xFFFFF1F4),
            border = Color(0xFF36222B),
            isDark = true
        )
        AppThemeId.EMERALD_MIST -> PaletteSpec(
            bg = Color(0xFF0A110F),
            surface = Color(0xFF121D1A),
            surfaceVariant = Color(0xFF1B2B26),
            primary = Color(0xFF6EE7B7),
            onPrimary = Color(0xFF052419),
            secondary = Color(0xFF5EEAD4),
            onBg = Color(0xFFE9F5F0),
            onSurfaceMuted = Color(0xFF8FAEA3),
            userBubble = Color(0xFF16382E),
            botBubble = Color(0xFF121D1A),
            thoughtBg = Color(0xFF0D1613),
            italicText = Color(0xFF94B5A9),
            dialogueText = Color(0xFFF0FDF8),
            border = Color(0xFF233831),
            isDark = true
        )
        AppThemeId.SOFT_CREAM -> PaletteSpec(
            bg = Color(0xFFF8F5EF),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFEDE8DF),
            primary = Color(0xFF6D4AFF),
            onPrimary = Color(0xFFFFFFFF),
            secondary = Color(0xFF8B5CF6),
            onBg = Color(0xFF1E1B28),
            onSurfaceMuted = Color(0xFF6B6578),
            userBubble = Color(0xFFECE6FF),
            botBubble = Color(0xFFFFFFFF),
            thoughtBg = Color(0xFFF2EFE8),
            italicText = Color(0xFF6C667E),
            dialogueText = Color(0xFF191624),
            border = Color(0xFFE0DACF),
            isDark = false
        )
    }

    val animSpec = tween<Color>(durationMillis = 280)
    val bg = animateColorAsState(palette.bg, animSpec, label = "bg").value
    val surface = animateColorAsState(palette.surface, animSpec, label = "surf").value
    val surfaceVar = animateColorAsState(palette.surfaceVariant, animSpec, label = "svar").value
    val primary = animateColorAsState(palette.primary, animSpec, label = "prim").value

    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = palette.onPrimary,
            primaryContainer = surfaceVar,
            onPrimaryContainer = palette.onBg,
            secondary = palette.secondary,
            background = bg,
            onBackground = palette.onBg,
            surface = surface,
            onSurface = palette.onBg,
            surfaceVariant = surfaceVar,
            onSurfaceVariant = palette.onSurfaceMuted,
            outline = palette.border,
            error = Color(0xFFF87171)
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = palette.onPrimary,
            primaryContainer = Color(0xFFE8E2FF),
            onPrimaryContainer = palette.onBg,
            secondary = palette.secondary,
            background = bg,
            onBackground = palette.onBg,
            surface = surface,
            onSurface = palette.onBg,
            surfaceVariant = surfaceVar,
            onSurfaceVariant = palette.onSurfaceMuted,
            outline = palette.border,
            error = Color(0xFFDC2626)
        )
    }

    val extras = LoomExtras(
        userBubble = palette.userBubble,
        botBubble = palette.botBubble,
        thoughtBg = palette.thoughtBg,
        italicText = palette.italicText,
        dialogueText = palette.dialogueText,
        subtleBorder = palette.border,
        isDark = palette.isDark
    )

    CompositionLocalProvider(LocalLoomExtras provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography(),
            shapes = Shapes(
                small = RoundedCornerShape(10.dp),
                medium = RoundedCornerShape(16.dp),
                large = RoundedCornerShape(22.dp)
            ),
            content = content
        )
    }
}

private data class PaletteSpec(
    val bg: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val primary: Color,
    val onPrimary: Color,
    val secondary: Color,
    val onBg: Color,
    val onSurfaceMuted: Color,
    val userBubble: Color,
    val botBubble: Color,
    val thoughtBg: Color,
    val italicText: Color,
    val dialogueText: Color,
    val border: Color,
    val isDark: Boolean
)
