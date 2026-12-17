package `in`.bansil.care.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val OledBlack = Color(0xFF0D0D0D)
val CardSurface = Color(0xFF1A1A1A)
val CardBorder = Color(0xFF2C2C2C)
val WarmGold = Color(0xFFF6D96B)
val GoldGlow = Color(0x4DF6D96B)
val EmeraldActive = Color(0xFF22C55E)
val CoralAlert = Color(0xFFEF4444)
val TextPrimary = Color(0xFFF3F4F6)
val TextSecondary = Color(0xFF9CA3AF)

private val BansilDarkColorScheme = darkColorScheme(
    primary = WarmGold,
    onPrimary = OledBlack,
    background = OledBlack,
    surface = CardSurface,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    outline = CardBorder
)

@Composable
fun BansilCareTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BansilDarkColorScheme,
        content = content
    )
}
