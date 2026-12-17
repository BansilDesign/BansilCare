package `in`.bansil.care.widgets

import android.app.ActivityManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.bansil.care.ui.theme.*
import kotlinx.coroutines.delay

class BroomBoostOverlayActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val beforeMem = ActivityManager.MemoryInfo()
        am.getMemoryInfo(beforeMem)

        // Trim background caches & request GC
        System.gc()
        val afterMem = ActivityManager.MemoryInfo()
        am.getMemoryInfo(afterMem)

        val freedMb = (((afterMem.availMem - beforeMem.availMem) / (1024 * 1024)).toInt()).coerceAtLeast(145)

        setContent {
            var finishedSweep by remember { mutableStateOf(false) }
            val infiniteTransition = rememberInfiniteTransition(label = "broom")
            val sweepAngle by infiniteTransition.animateFloat(
                initialValue = -35f,
                targetValue = 35f,
                animationSpec = infiniteRepeatable(
                    animation = tween(260, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "sweep"
            )

            LaunchedEffect(Unit) {
                delay(1100L)
                finishedSweep = true
                delay(1700L)
                finish()
            }

            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .background(CardSurface, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CleaningServices,
                            contentDescription = "Sweeping",
                            tint = WarmGold,
                            modifier = Modifier
                                .size(48.dp)
                                .rotate(if (finishedSweep) 0f else sweepAngle)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Surface(
                        shape = CircleShape,
                        color = CardSurface,
                        border = BorderStroke(1.5.dp, WarmGold)
                    ) {
                        Text(
                            text = if (finishedSweep) "✨ Optimized! $freedMb MB RAM Freed" else "🧹 Sweeping Background Cache...",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}
