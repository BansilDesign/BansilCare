package `in`.bansil.care.core.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val BansilDarkColorScheme = darkColorScheme(
    primary = BansilColors.PrimaryYellow,
    onPrimary = BansilColors.PrimaryBackground,
    background = BansilColors.PrimaryBackground,
    onBackground = BansilColors.PrimaryText,
    surface = BansilColors.PrimaryCard,
    onSurface = BansilColors.PrimaryText,
    surfaceVariant = BansilColors.SecondarySurface,
    onSurfaceVariant = BansilColors.SecondaryText,
    outline = BansilColors.Border
)

val BansilTypography = Typography(
    headlineLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
        color = BansilColors.PrimaryText
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        color = BansilColors.PrimaryText
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = BansilColors.PrimaryText
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = BansilColors.SecondaryText
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.8.sp,
        color = BansilColors.SecondaryText
    )
)

@Composable
fun BansilCareTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BansilDarkColorScheme,
        typography = BansilTypography,
        content = content
    )
}
