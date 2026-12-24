package org.simplestudy.app

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Simple Study Design System v1.
 *
 * Shared visual tokens for the app. Keep colors, typography, and component
 * shapes centralized here so every screen feels like part of one product.
 */
object SimpleStudyColors {
    val Navy = Color(0xFF082B63)
    val DeepNavy = Color(0xFF061E49)
    val Blue = Color(0xFF1769D2)
    val BrightBlue = Color(0xFF2587F5)
    val LightBlue = Color(0xFFEAF3FF)
    val Teal = Color(0xFF0C9F9A)
    val LightTeal = Color(0xFFE5F7F5)
    val Gold = Color(0xFFFFC247)
    val LightGold = Color(0xFFFFF5D9)
    val Purple = Color(0xFF7652C8)
    val LightPurple = Color(0xFFF0EAFE)
    val Green = Color(0xFF269B59)
    val LightGreen = Color(0xFFE8F7ED)
    val Orange = Color(0xFFE98522)
    val LightOrange = Color(0xFFFFF0DF)
    val Page = Color(0xFFF5F8FD)
    val Surface = Color(0xFFFFFFFF)
    val Text = Color(0xFF172B4D)
    val MutedText = Color(0xFF62728A)
    val Divider = Color(0xFFDCE5F1)
    val Error = Color(0xFFB42318)
}

private val SimpleStudyLightColors = lightColorScheme(
    primary = SimpleStudyColors.Blue,
    onPrimary = Color.White,
    primaryContainer = SimpleStudyColors.LightBlue,
    onPrimaryContainer = SimpleStudyColors.Navy,
    secondary = SimpleStudyColors.Teal,
    onSecondary = Color.White,
    secondaryContainer = SimpleStudyColors.LightTeal,
    onSecondaryContainer = SimpleStudyColors.Navy,
    tertiary = SimpleStudyColors.Gold,
    onTertiary = SimpleStudyColors.Navy,
    tertiaryContainer = SimpleStudyColors.LightGold,
    onTertiaryContainer = SimpleStudyColors.Navy,
    background = SimpleStudyColors.Page,
    onBackground = SimpleStudyColors.Text,
    surface = SimpleStudyColors.Surface,
    onSurface = SimpleStudyColors.Text,
    surfaceVariant = SimpleStudyColors.LightBlue,
    onSurfaceVariant = SimpleStudyColors.MutedText,
    outline = SimpleStudyColors.Divider,
    error = SimpleStudyColors.Error,
    onError = Color.White
)

private val SimpleStudyTypography = Typography().copy(
    headlineLarge = Typography().headlineLarge.copy(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold
    ),
    headlineMedium = Typography().headlineMedium.copy(
        fontSize = 25.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold
    ),
    titleLarge = Typography().titleLarge.copy(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = Typography().titleMedium.copy(
        fontSize = 17.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = Typography().bodyLarge.copy(
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = Typography().bodyMedium.copy(
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    labelLarge = Typography().labelLarge.copy(
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold
    )
)

private val SimpleStudyShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun SimpleStudyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SimpleStudyLightColors,
        typography = SimpleStudyTypography,
        shapes = SimpleStudyShapes,
        content = content
    )
}
