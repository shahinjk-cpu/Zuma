package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.LevelProgressEntity
import com.example.data.local.PlayerProfileEntity
import com.example.game.TempleLevelConfig
import com.example.game.TempleLevels
import com.example.i18n.LocalStrings
import com.example.ui.components.TempleCard
import com.example.ui.components.TempleTopBar
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JungleDeep
import com.example.ui.theme.JungleNight
import com.example.ui.theme.ParchmentMuted
import com.example.ui.theme.RadiantRuby
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.TempleGold
import com.example.ui.theme.TempleGoldBright
import com.example.ui.theme.TempleMossBorder
import com.example.ui.theme.VividEmerald

@Composable
fun LevelSelectScreen(
    profile: PlayerProfileEntity,
    levelProgress: List<LevelProgressEntity>,
    onSelectLevel: (Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val strings = LocalStrings.current
    val progressMap = remember(levelProgress) { levelProgress.associateBy { it.levelId } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(JungleDeep, JungleNight)))
            .safeDrawingPadding()
    ) {
        TempleTopBar(
            title = strings.selectArena,
            gold = profile.gold,
            onBack = onBack
        )

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 165.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(TempleLevels.all, key = { it.id }) { config ->
                val unlocked = config.id <= profile.highestLevel
                val prog = progressMap[config.id]
                val arenaTitle = strings.arenaNames.getOrElse(config.id - 1) { "${strings.levelLabel} ${config.id}" }

                ArenaLevelCard(
                    config = config,
                    title = arenaTitle,
                    unlocked = unlocked,
                    stars = prog?.stars ?: 0,
                    bestScore = prog?.bestScore ?: 0,
                    onClick = { if (unlocked) onSelectLevel(config.id) }
                )
            }
        }
    }
}

@Composable
private fun ArenaLevelCard(
    config: TempleLevelConfig,
    title: String,
    unlocked: Boolean,
    stars: Int,
    bestScore: Int,
    onClick: () -> Unit
) {
    val strings = LocalStrings.current
    val previewPath = remember(config.id) { config.buildPath() }

    TempleCard(
        borderColor = if (unlocked) TempleGold.copy(alpha = 0.6f) else TempleMossBorder.copy(alpha = 0.45f),
        modifier = Modifier
            .testTag("level_card_${config.id}")
            .fillMaxWidth()
            .clickable(enabled = unlocked, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${strings.levelLabel} ${config.id}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (unlocked) TempleGoldBright else ParchmentMuted
                )
                Row {
                    for (i in 1..3) {
                        Icon(
                            imageVector = if (i <= stars) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = null,
                            tint = if (i <= stars) TempleGoldBright else TempleMossBorder,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Mini spline track preview Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(JungleNight.copy(alpha = 0.85f))
                    .border(1.dp, TempleMossBorder.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                    val p = Path()
                    val samples = previewPath.samples
                    if (samples.isNotEmpty()) {
                        p.moveTo(samples[0].x * size.width, samples[0].y * size.height)
                        for (i in 4 until samples.size step 4) {
                            p.lineTo(samples[i].x * size.width, samples[i].y * size.height)
                        }
                        val last = samples.last()
                        p.lineTo(last.x * size.width, last.y * size.height)
                    }
                    drawPath(
                        path = p,
                        color = if (unlocked) VividEmerald else ParchmentMuted.copy(alpha = 0.3f),
                        style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    // Turret dot
                    drawCircle(
                        color = if (unlocked) TempleGoldBright else ParchmentMuted.copy(alpha = 0.4f),
                        radius = 7f,
                        center = Offset(config.turretPos.x * size.width, config.turretPos.y * size.height)
                    )
                    // Skull end dot
                    val end = samples.last()
                    drawCircle(
                        color = if (unlocked) RadiantRuby else ParchmentMuted.copy(alpha = 0.3f),
                        radius = 6f,
                        center = Offset(end.x * size.width, end.y * size.height)
                    )
                }

                if (!unlocked) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(JungleNight.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = strings.locked,
                            tint = ParchmentMuted,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (unlocked) IvoryText else ParchmentMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (bestScore > 0) "${strings.bestLabel}: $bestScore" else "+${config.goldReward} ${strings.goldLabel}",
                style = TabularNumberStyle.copy(
                    fontSize = MaterialTheme.typography.labelSmall.fontSize,
                    color = if (bestScore > 0) VividEmerald else TempleGold
                ),
                maxLines = 1
            )
        }
    }
}
