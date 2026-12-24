package `in`.bansil.care.core.design.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.bansil.care.core.design.BansilColors
import `in`.bansil.care.core.design.BansilTokens

/**
 * Mathematically strict 1:1 circular gauge.
 * Progress is strictly derived from real system telemetry (0f..1f).
 */
@Composable
fun CircularHealthGauge(
    progress: Float,
    primaryValueText: String,
    subtitleText: String,
    modifier: Modifier = Modifier,
    diameter: Dp = 196.dp,
    strokeWidth: Dp = BansilTokens.GaugeStrokeWidth
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clampedProgress,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "gauge_sweep"
    )

    Box(
        modifier = modifier
            .size(diameter)
            .aspectRatio(1f), // Enforces exact 1:1 square bounding box
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val arcDiameter = size.minDimension - strokePx
            val topLeft = Offset(
                x = (size.width - arcDiameter) / 2f,
                y = (size.height - arcDiameter) / 2f
            )
            val arcSize = Size(arcDiameter, arcDiameter)
            val strokeStyle = Stroke(width = strokePx, cap = StrokeCap.Round)

            // 270-degree open bottom arc (starts at 135 deg, sweeps 270 deg)
            val startAngle = 135f
            val maxSweep = 270f

            // Track
            drawArc(
                color = BansilColors.SecondarySurface,
                startAngle = startAngle,
                sweepAngle = maxSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = strokeStyle
            )

            // Active Yellow Value Arc
            if (animatedProgress > 0f) {
                drawArc(
                    color = BansilColors.PrimaryYellow,
                    startAngle = startAngle,
                    sweepAngle = maxSweep * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = strokeStyle
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = primaryValueText,
                style = MaterialTheme.typography.headlineLarge
            )
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
