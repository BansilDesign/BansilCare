package `in`.bansil.care.core.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object BansilTokens {
    // Spacing scale
    val SpaceXXS: Dp = 4.dp
    val SpaceXS: Dp  = 8.dp
    val SpaceSM: Dp  = 12.dp
    val SpaceMD: Dp  = 16.dp
    val SpaceLG: Dp  = 20.dp
    val SpaceXL: Dp  = 24.dp
    val SpaceXXL: Dp = 32.dp

    // Corner radii
    val RadiusSM: Dp   = 10.dp
    val RadiusMD: Dp   = 16.dp
    val RadiusLG: Dp   = 22.dp
    val RadiusPill: Dp = 100.dp

    val ShapeCard      = RoundedCornerShape(RadiusLG)
    val ShapeContainer = RoundedCornerShape(RadiusMD)
    val ShapeButton    = RoundedCornerShape(RadiusMD)
    val ShapePill      = RoundedCornerShape(RadiusPill)

    // Borders & Strokes
    val BorderHairline: Dp = 1.dp
    val GaugeStrokeWidth: Dp = 14.dp

    // Component Dimensions
    val ButtonHeightPrimary: Dp = 54.dp
    val BottomNavHeight: Dp     = 68.dp
    val IconSizeSM: Dp          = 18.dp
    val IconSizeMD: Dp          = 22.dp
    val IconSizeLG: Dp          = 26.dp
}
