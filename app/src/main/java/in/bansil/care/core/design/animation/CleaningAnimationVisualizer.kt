package `in`.bansil.care.core.design.animation

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.bansil.care.core.design.BansilColors
import `in`.bansil.care.features.livemonitor.CleaningAnimationStyle
import kotlin.math.cos
import kotlin.math.sin

/**
 * Widget-compatible discrete frame helper (Phase 4 ready).
 * Maps continuous progress (0f..1f) into discrete keyframe indices for RemoteViews widgets.
 */
object WidgetAnimationFrameHelper {
    fun toDiscreteFrameIndex(progress: Float, totalFrames: Int = 8): Int {
        return ((progress.coerceIn(0f, 0.999f)) * totalFrames).toInt()
    }
}

@Composable
fun CleaningAnimationVisualizer(
    isRunning: Boolean,
    isCompleted: Boolean,
    progress: Float,
    style: CleaningAnimationStyle,
    animationEnabled: Boolean,
    statusLabel: String,
    modifier: Modifier = Modifier,
    diameter: Dp = 156.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "cleaning_loop")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_phase"
    )

    val effectivePulse = if (isRunning && animationEnabled) pulse else 0f

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(diameter)
                .aspectRatio(1f),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = 12.dp.toPx()
                val arcSize = Size(size.width - strokePx, size.height - strokePx)
                val topLeft = Offset(strokePx / 2f, strokePx / 2f)

                drawArc(
                    color = BansilColors.SecondarySurface,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx)
                )

                val sweep = (progress.coerceIn(0f, 1f)) * 360f
                if (sweep > 0f) {
                    drawArc(
                        color = BansilColors.PrimaryYellow,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }

                // Lightweight dust particle convergence for PARTICLE_BIN style
                if (isRunning && animationEnabled && style == CleaningAnimationStyle.PARTICLE_BIN) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = (size.minDimension * 0.34f) * (1f - effectivePulse * 0.65f)
                    for (i in 0 until 6) {
                        val angle = (i * 60.0 + effectivePulse * 45.0) * (Math.PI / 180.0)
                        drawCircle(
                            color = BansilColors.PrimaryYellow,
                            radius = 4.dp.toPx() * (1f - effectivePulse * 0.4f),
                            center = Offset(
                                x = center.x + (cos(angle) * radius).toFloat(),
                                y = center.y + (sin(angle) * radius).toFloat()
                            )
                        )
                    }
                }
            }

            if (isCompleted && !isRunning) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "Completed",
                    tint = BansilColors.PrimaryYellow,
                    modifier = Modifier.size(54.dp)
                )
            } else {
                when (style) {
                    CleaningAnimationStyle.BROOM_SWEEP -> {
                        Icon(
                            imageVector = Icons.Outlined.CleaningServices,
                            contentDescription = "Sweeping",
                            tint = BansilColors.PrimaryYellow,
                            modifier = Modifier
                                .size(48.dp)
                                .graphicsLayer {
                                    rotationZ = if (isRunning && animationEnabled) (effectivePulse - 0.5f) * 34f else 0f
                                }
                        )
                    }
                    CleaningAnimationStyle.ROCKET_BOOST -> {
                        Icon(
                            imageVector = Icons.Outlined.RocketLaunch,
                            contentDescription = "Boosting",
                            tint = BansilColors.PrimaryYellow,
                            modifier = Modifier
                                .size(48.dp)
                                .graphicsLayer {
                                    translationY = if (isRunning && animationEnabled) -effectivePulse * 18f else 0f
                                }
                        )
                    }
                    CleaningAnimationStyle.PARTICLE_BIN -> {
                        Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = "Dustbin",
                            tint = BansilColors.PrimaryYellow,
                            modifier = Modifier.size(46.dp)
                        )
                    }
                    CleaningAnimationStyle.CIRCULAR_RING -> {
                        Text(
                            text = "${(progress.coerceIn(0f, 1f) * 100).toInt()}%",
                            style = MaterialTheme.typography.headlineLarge,
                            color = BansilColors.PrimaryYellow
                        )
                    }
                }
            }
        }

        Text(
            text = statusLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = BansilColors.SecondaryText
        )
    }
}
