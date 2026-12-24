package `in`.bansil.care.core.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import `in`.bansil.care.core.design.BansilColors
import `in`.bansil.care.core.design.BansilTokens

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = BansilTokens.ShapeCard,
    backgroundColor: Color = BansilColors.GlassSurface,
    borderColor: Color = BansilColors.Border,
    contentPadding: Dp = BansilTokens.SpaceMD,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val glassRimBrush = Brush.verticalGradient(
        colors = listOf(BansilColors.GlassHighlight, Color.Transparent)
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor)
            .background(glassRimBrush)
            .border(BansilTokens.BorderHairline, borderColor, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content
    )
}
