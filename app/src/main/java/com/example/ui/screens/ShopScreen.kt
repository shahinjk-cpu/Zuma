package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PlayerProfileEntity
import com.example.data.shop.ShopCatalog
import com.example.data.shop.ShopCategory
import com.example.data.shop.ShopItem
import com.example.game.ExplosionEffect
import com.example.game.MarbleSkin
import com.example.game.PowerUpType
import com.example.game.TurretSkin
import com.example.i18n.LocalStrings
import com.example.ui.canvas.MarblePreviewCanvas
import com.example.ui.canvas.TurretPreviewCanvas
import com.example.ui.components.GoldActionButton
import com.example.ui.components.SecondaryTempleButton
import com.example.ui.components.TempleCard
import com.example.ui.components.TempleTopBar
import com.example.ui.theme.BrightTurquoise
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JungleDeep
import com.example.ui.theme.JungleNight
import com.example.ui.theme.MysticAmethyst
import com.example.ui.theme.ParchmentMuted
import com.example.ui.theme.RadiantRuby
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.TempleGold
import com.example.ui.theme.TempleGoldBright
import com.example.ui.theme.TempleMossBorder
import com.example.ui.theme.VividEmerald
import com.example.viewmodel.ShopEvent

@Composable
fun ShopScreen(
    profile: PlayerProfileEntity,
    onPurchaseOrEquip: (String, (ShopEvent) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val strings = LocalStrings.current
    var selectedCategory by remember { mutableStateOf(ShopCategory.POWERUP) }
    var feedbackBanner by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    val items = remember(selectedCategory) { ShopCatalog.byCategory(selectedCategory) }
    val ownedSet = remember(profile.ownedItemsCsv) { profile.ownedItemSet() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(JungleDeep, JungleNight)))
            .safeDrawingPadding()
    ) {
        TempleTopBar(
            title = strings.shop,
            gold = profile.gold,
            onBack = onBack
        )

        // Category Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val tabs = listOf(
                ShopCategory.POWERUP to strings.shopPowerUps,
                ShopCategory.TURRET_SKIN to strings.shopTurrets,
                ShopCategory.MARBLE_SKIN to strings.shopMarbles,
                ShopCategory.EFFECT to strings.shopEffects
            )
            tabs.forEach { (cat, label) ->
                val active = cat == selectedCategory
                Box(
                    modifier = Modifier
                        .testTag("shop_tab_${cat.name.lowercase()}")
                        .weight(1f)
                        .defaultMinSize(minHeight = 44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) TempleGold else JungleNight.copy(alpha = 0.78f))
                        .border(1.dp, if (active) TempleGoldBright else TempleMossBorder, RoundedCornerShape(12.dp))
                        .clickable {
                            selectedCategory = cat
                            feedbackBanner = null
                        }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) JungleNight else IvoryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        AnimatedVisibility(visible = feedbackBanner != null) {
            feedbackBanner?.let { (msg, ok) ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background((if (ok) VividEmerald else RadiantRuby).copy(alpha = 0.2f))
                        .border(1.dp, if (ok) VividEmerald else RadiantRuby, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(text = msg, style = MaterialTheme.typography.bodyMedium, color = IvoryText)
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 165.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(items, key = { it.id }) { item ->
                val isOwned = item.category != ShopCategory.POWERUP && (item.id in ownedSet || item.price == 0)
                val isEquipped = when (item.category) {
                    ShopCategory.TURRET_SKIN -> profile.equippedTurretSkin == item.id
                    ShopCategory.MARBLE_SKIN -> profile.equippedMarbleSkin == item.id
                    ShopCategory.EFFECT -> profile.equippedEffect == item.id
                    ShopCategory.POWERUP -> false
                }
                val currentCount = when (item.powerUpType) {
                    PowerUpType.BOMB -> profile.powerUpBomb
                    PowerUpType.SLOW -> profile.powerUpSlow
                    PowerUpType.LASER -> profile.powerUpLaser
                    PowerUpType.REVERSE -> profile.powerUpReverse
                    null -> 0
                }

                ShopItemCard(
                    item = item,
                    isOwned = isOwned,
                    isEquipped = isEquipped,
                    ownedPowerCount = currentCount,
                    onClick = {
                        onPurchaseOrEquip(item.id) { ev ->
                            feedbackBanner = when (ev) {
                                ShopEvent.PURCHASED -> strings.purchaseSuccess to true
                                ShopEvent.EQUIPPED -> strings.equipped to true
                                ShopEvent.INSUFFICIENT_GOLD -> strings.notEnoughGold to false
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ShopItemCard(
    item: ShopItem,
    isOwned: Boolean,
    isEquipped: Boolean,
    ownedPowerCount: Int,
    onClick: () -> Unit
) {
    val strings = LocalStrings.current
    val name = strings.shopNames[item.id] ?: item.id
    val desc = strings.shopDescs[item.id] ?: ""

    TempleCard(
        borderColor = when {
            isEquipped -> VividEmerald
            isOwned -> TempleGold.copy(alpha = 0.65f)
            else -> TempleMossBorder
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Live Visual Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(JungleNight.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                when (item.category) {
                    ShopCategory.POWERUP -> {
                        val (icon, tint) = when (item.powerUpType) {
                            PowerUpType.BOMB -> Icons.Filled.LocalFireDepartment to RadiantRuby
                            PowerUpType.SLOW -> Icons.Filled.AcUnit to BrightTurquoise
                            PowerUpType.LASER -> Icons.Filled.Flare to TempleGoldBright
                            PowerUpType.REVERSE -> Icons.Filled.FastRewind to VividEmerald
                            null -> Icons.Filled.Flare to TempleGold
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = name,
                            tint = tint,
                            modifier = Modifier.size(44.dp)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(tint.copy(alpha = 0.25f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "x$ownedPowerCount",
                                style = TabularNumberStyle.copy(color = IvoryText, fontSize = MaterialTheme.typography.labelSmall.fontSize)
                            )
                        }
                    }
                    ShopCategory.TURRET_SKIN -> {
                        TurretPreviewCanvas(
                            skin = TurretSkin.fromId(item.id),
                            modifier = Modifier.size(74.dp)
                        )
                    }
                    ShopCategory.MARBLE_SKIN -> {
                        MarblePreviewCanvas(
                            skin = MarbleSkin.fromId(item.id),
                            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp)
                        )
                    }
                    ShopCategory.EFFECT -> {
                        EffectPreviewSwatch(effect = ExplosionEffect.fromId(item.id))
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = IvoryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = desc,
                style = MaterialTheme.typography.bodyMedium,
                color = ParchmentMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.height(36.dp)
            )
            Spacer(Modifier.height(10.dp))

            when {
                isEquipped -> {
                    SecondaryTempleButton(
                        text = strings.equipped,
                        icon = Icons.Filled.Check,
                        accentColor = VividEmerald,
                        enabled = false,
                        onClick = {},
                        modifier = Modifier.fillMaxWidth(),
                        testTagName = "shop_btn_${item.id}"
                    )
                }
                isOwned -> {
                    SecondaryTempleButton(
                        text = strings.equip,
                        accentColor = TempleGold,
                        onClick = onClick,
                        modifier = Modifier.fillMaxWidth(),
                        testTagName = "shop_btn_${item.id}"
                    )
                }
                else -> {
                    GoldActionButton(
                        text = "${strings.buy} · ${item.price}",
                        icon = Icons.Filled.MonetizationOn,
                        onClick = onClick,
                        modifier = Modifier.fillMaxWidth(),
                        testTagName = "shop_btn_${item.id}"
                    )
                }
            }
        }
    }
}

@Composable
private fun EffectPreviewSwatch(effect: ExplosionEffect) {
    val colors = when (effect) {
        ExplosionEffect.EMERALD_SPARK -> listOf(VividEmerald, TempleGoldBright)
        ExplosionEffect.GOLDEN_LIGHTNING -> listOf(TempleGoldBright, Color.White)
        ExplosionEffect.SOLAR_FLARE -> listOf(RadiantRuby, TempleGold)
        ExplosionEffect.COSMIC_DUST -> listOf(MysticAmethyst, BrightTurquoise)
    }
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        drawCircle(
            brush = Brush.radialGradient(listOf(colors[0].copy(alpha = 0.5f), Color.Transparent), Offset(cx, cy), size.minDimension * 0.45f),
            radius = size.minDimension * 0.45f,
            center = Offset(cx, cy)
        )
        for (i in 0 until 12) {
            val angle = i * (Math.PI * 2.0 / 12.0)
            val dist = size.minDimension * (0.22f + (i % 3) * 0.08f)
            val px = cx + kotlin.math.cos(angle).toFloat() * dist
            val py = cy + kotlin.math.sin(angle).toFloat() * dist
            drawCircle(
                color = colors[i % colors.size],
                radius = 4f + (i % 2) * 3f,
                center = Offset(px, py)
            )
        }
    }
}
