package `in`.bansil.care.core.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import `in`.bansil.care.core.design.BansilColors
import `in`.bansil.care.core.design.BansilTokens

enum class PrimaryTab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Outlined.Speed),
    TOOLS("tools", "Tools", Icons.Outlined.GridView),
    REPORTS("reports", "Reports", Icons.Outlined.Assessment),
    PROFILE("profile", "Profile", Icons.Outlined.PersonOutline)
}

@Composable
fun BansilBottomBar(
    currentRoute: String?,
    onSelectTab: (PrimaryTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = BansilTokens.SpaceMD, vertical = BansilTokens.SpaceXS)
            .height(BansilTokens.BottomNavHeight)
            .clip(BansilTokens.ShapePill)
            .background(BansilColors.PrimaryCard)
            .border(BansilTokens.BorderHairline, BansilColors.Border, BansilTokens.ShapePill)
            .padding(horizontal = BansilTokens.SpaceXS),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PrimaryTab.entries.forEach { tab ->
            val selected = currentRoute == tab.route
            val contentColor = if (selected) BansilColors.PrimaryYellow else BansilColors.SecondaryText
            val bgColor = if (selected) BansilColors.YellowSubtle else BansilColors.PrimaryCard

            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .clip(BansilTokens.ShapePill)
                    .background(bgColor)
                    .clickable { onSelectTab(tab) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = contentColor,
                    modifier = Modifier.size(BansilTokens.IconSizeMD)
                )
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor
                )
            }
        }
    }
}
