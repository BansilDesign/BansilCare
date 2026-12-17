package `in`.bansil.care.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.bansil.care.ui.theme.*

@Composable
fun PillActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingBadge: @Composable (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = CardSurface,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(Color(0xFF26241B), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = WarmGold,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
            if (trailingBadge != null) {
                trailingBadge()
            }
        }
    }
}

@Composable
fun PillToggleCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    PillActionCard(
        icon = icon,
        title = title,
        subtitle = subtitle,
        onClick = { onCheckedChange(!checked) },
        trailingBadge = {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = OledBlack,
                    checkedTrackColor = WarmGold,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = Color(0xFF2A2A2A)
                )
            )
        }
    )
}

@Composable
fun HeroHealthArc(
    healthPercent: Int,
    ramPercent: Int,
    storagePercent: Int
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(240.dp)) {
            val strokeWidth = 18.dp.toPx()
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

            // Background Track
            drawArc(
                color = Color(0xFF262626),
                startAngle = 160f,
                sweepAngle = 220f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            // Gold Progress Sweep
            drawArc(
                color = WarmGold,
                startAngle = 160f,
                sweepAngle = 220f * (healthPercent / 100f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 24.dp)
        ) {
            Text(
                text = "RAM $ramPercent%  •  Disk $storagePercent%",
                color = WarmGold,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "$healthPercent%",
                color = TextPrimary,
                fontSize = 52.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Device Health • Optimal",
                color = TextSecondary,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
fun FloatingFiveCircleDock(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    onCenterBoostClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        shape = CircleShape,
        color = CardSurface,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockCircleIcon(Icons.Rounded.GridView, selectedTab == 0) { onTabSelected(0) }
            DockCircleIcon(Icons.Rounded.BatteryChargingFull, selectedTab == 1) { onTabSelected(1) }

            // Center Glowing Yellow Broom Action Button
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .shadow(16.dp, CircleShape, ambientColor = WarmGold, spotColor = WarmGold)
                    .background(WarmGold, CircleShape)
                    .clip(CircleShape)
                    .clickable(onClick = onCenterBoostClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CleaningServices,
                    contentDescription = "Quick Boost",
                    tint = OledBlack,
                    modifier = Modifier.size(28.dp)
                )
            }

            DockCircleIcon(Icons.Rounded.Shield, selectedTab == 2) { onTabSelected(2) }
            DockCircleIcon(Icons.Rounded.Schedule, selectedTab == 3) { onTabSelected(3) }
        }
    }
}

@Composable
private fun DockCircleIcon(
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .background(
                color = if (selected) Color(0xFF2B281B) else Color(0xFF232323),
                shape = CircleShape
            )
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) WarmGold else TextSecondary,
            modifier = Modifier.size(22.dp)
        )
    }
}
