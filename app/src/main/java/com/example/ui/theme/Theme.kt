package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.preferences.ThemeMode

@Immutable
data class ChatExtendedColors(
    val outgoingBubble: Color,
    val onOutgoingBubble: Color,
    val incomingBubble: Color,
    val onIncomingBubble: Color,
    val systemBannerBg: Color,
    val systemBannerContent: Color,
    val readTick: Color,
    val deliveredTick: Color,
    val statusRingUnseen: Color,
    val statusRingSeen: Color,
    val missedCall: Color,
    val incomingCall: Color,
    val verifiedBadge: Color,
    val wallpaperOverlay: Color,
    val callGradientTop: Color,
    val callGradientBottom: Color,
    val endCallRed: Color,
    val isDark: Boolean
)

private val LightChatColors = ChatExtendedColors(
    outgoingBubble = Color(0xFFD2F4E3),
    onOutgoingBubble = Color(0xFF072318),
    incomingBubble = Color(0xFFFFFFFF),
    onIncomingBubble = Color(0xFF101D18),
    systemBannerBg = Color(0xFFFFF6DE),
    systemBannerContent = Color(0xFF6B4400),
    readTick = Color(0xFF0284C7),
    deliveredTick = Color(0xFF5D7369),
    statusRingUnseen = Color(0xFF12A36F),
    statusRingSeen = Color(0xFFB5C4BD),
    missedCall = Color(0xFFD32F2F),
    incomingCall = Color(0xFF0B875B),
    verifiedBadge = Color(0xFF0B6E4F),
    wallpaperOverlay = Color(0x40EEF3F0),
    callGradientTop = Color(0xFF073628),
    callGradientBottom = Color(0xFF04140F),
    endCallRed = Color(0xFFE53935),
    isDark = false
)

private val DarkChatColors = ChatExtendedColors(
    outgoingBubble = Color(0xFF0C4A35),
    onOutgoingBubble = Color(0xFFE6F7F0),
    incomingBubble = Color(0xFF182822),
    onIncomingBubble = Color(0xFFE4EFEA),
    systemBannerBg = Color(0xFF222A1E),
    systemBannerContent = Color(0xFFF3CF82),
    readTick = Color(0xFF38BDF8),
    deliveredTick = Color(0xFF8AA399),
    statusRingUnseen = Color(0xFF28D69B),
    statusRingSeen = Color(0xFF3D524A),
    missedCall = Color(0xFFFF6B6B),
    incomingCall = Color(0xFF28D69B),
    verifiedBadge = Color(0xFF28D69B),
    wallpaperOverlay = Color(0xE809120F),
    callGradientTop = Color(0xFF082D21),
    callGradientBottom = Color(0xFF030B08),
    endCallRed = Color(0xFFEF4444),
    isDark = true
)

val LocalChatColors = staticCompositionLocalOf { LightChatColors }

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimaryLight,
    onPrimary = OnEmeraldPrimaryLight,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = OnEmeraldContainerLight,
    secondary = MintSecondaryLight,
    onSecondary = OnMintSecondaryLight,
    secondaryContainer = MintContainerLight,
    onSecondaryContainer = OnMintContainerLight,
    tertiary = AmberTertiaryLight,
    onTertiary = OnAmberTertiaryLight,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = OnAmberTertiaryContainerLight,
    background = BackgroundLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = OnEmeraldPrimaryDark,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = OnEmeraldContainerDark,
    secondary = MintSecondaryDark,
    onSecondary = OnMintSecondaryDark,
    secondaryContainer = MintContainerDark,
    onSecondaryContainer = OnMintContainerDark,
    tertiary = AmberTertiaryDark,
    onTertiary = OnAmberTertiaryDark,
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = OnAmberTertiaryContainerDark,
    background = BackgroundDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

val CipherChatShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CipherChatTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val chatColors = if (darkTheme) DarkChatColors else LightChatColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalChatColors provides chatColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CipherChatTypography,
            shapes = CipherChatShapes,
            content = content
        )
    }
}
