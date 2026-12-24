package `in`.bansil.care.core.design

import androidx.compose.ui.graphics.Color

object BansilColors {
    val PrimaryBackground = Color(0xFF000000) // Pure OLED Black
    val PrimaryYellow     = Color(0xFFFBBD05) // Brand Yellow
    val PrimaryCard       = Color(0xFF0D0D0D) // Elevated OLED Card
    val SecondarySurface  = Color(0xFF181818) // Interactive / Pill Surface
    val PrimaryText       = Color(0xFFFFFFFF) // Pure White
    val SecondaryText     = Color(0xFFA3A3A3) // Neutral Muted Text
    val Border            = Color(0xFF292929) // Crisp 1dp Hairline Border

    // Controlled Liquid Glass overlays (Restrained transparency on #000000)
    val GlassSurface      = Color(0xCC0D0D0D) // 80% opaque #0D0D0D
    val GlassHighlight    = Color(0x14FFFFFF) // Subtle 8% white top rim
    val YellowSubtle      = Color(0x1FFBBD05) // 12% yellow active tint
}
