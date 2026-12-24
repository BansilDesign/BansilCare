package `in`.bansil.care.features.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import `in`.bansil.care.core.design.BansilColors
import `in`.bansil.care.core.design.BansilTokens
import `in`.bansil.care.core.design.components.LiquidGlassCard
import `in`.bansil.care.core.navigation.FeatureEntry
import `in`.bansil.care.core.navigation.FeatureRegistry

@Composable
fun ToolsMenuScreen(
    onSelectFeature: (FeatureEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val groupedTools = remember { FeatureRegistry.groupedByCategory() }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(BansilColors.PrimaryBackground)
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = BansilTokens.SpaceMD,
            end = BansilTokens.SpaceMD,
            top = BansilTokens.SpaceSM,
            bottom = 104.dp
        ),
        verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceMD)
    ) {
        item {
            Text(
                text = "Tools & Utilities",
                style = MaterialTheme.typography.headlineLarge
            )
        }

        groupedTools.forEach { (category, features) ->
            item(key = category.name) {
                Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
                    Text(
                        text = category.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = BansilColors.PrimaryYellow,
                        modifier = Modifier.padding(start = BansilTokens.SpaceXXS)
                    )

                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = 0.dp
                    ) {
                        Column {
                            features.forEachIndexed { index, feature ->
                                ToolMenuRow(
                                    entry = feature,
                                    onClick = { onSelectFeature(feature) }
                                )
                                if (index < features.lastIndex) {
                                    HorizontalDivider(
                                        color = BansilColors.Border,
                                        thickness = BansilTokens.BorderHairline,
                                        modifier = Modifier.padding(start = 52.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolMenuRow(
    entry: FeatureEntry,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = BansilTokens.SpaceMD, vertical = BansilTokens.SpaceSM),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
    ) {
        Icon(
            imageVector = entry.icon,
            contentDescription = entry.title,
            tint = BansilColors.PrimaryYellow,
            modifier = Modifier.size(BansilTokens.IconSizeMD)
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = entry.description,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = BansilColors.SecondaryText,
            modifier = Modifier.size(BansilTokens.IconSizeSM)
        )
    }
}