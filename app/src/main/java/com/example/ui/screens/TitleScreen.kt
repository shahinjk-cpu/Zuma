package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PlayerProfileEntity
import com.example.game.TurretSkin
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.canvas.TurretPreviewCanvas
import com.example.ui.components.GoldActionButton
import com.example.ui.components.GoldBalancePill
import com.example.ui.components.GoogleSignInTempleButton
import com.example.ui.components.LanguageSelectorRow
import com.example.ui.components.SecondaryTempleButton
import com.example.ui.components.SyncStatusChip
import com.example.ui.components.TempleCard
import com.example.ui.theme.BrightTurquoise
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JungleDeep
import com.example.ui.theme.JungleNight
import com.example.ui.theme.ParchmentMuted
import com.example.ui.theme.RadiantRuby
import com.example.ui.theme.TempleGold
import com.example.ui.theme.TempleGoldBright
import com.example.ui.theme.TempleMossBorder
import com.example.ui.theme.TempleStone
import com.example.ui.theme.VividEmerald
import com.example.viewmodel.SyncState
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun TitleScreen(
    profile: PlayerProfileEntity,
    syncState: SyncState,
    isSignedIn: Boolean,
    canClaimDaily: Boolean,
    onPlayCampaign: () -> Unit,
    onOpenDuel: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onClaimDaily: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onToggleSfx: (Boolean) -> Unit,
    onUpdateName: (String) -> Unit,
    onSyncNow: () -> Unit,
    onAuthSuccess: () -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalStrings.current
    var showSettings by remember { mutableStateOf(false) }
    var showAuthModal by remember { mutableStateOf(false) }
    var bannerMessage by remember { mutableStateOf<String?>(null) }

    var animTime by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameTime ->
                if (lastNanos != 0L) {
                    animTime += ((frameTime - lastNanos) / 1_000_000_000f).coerceAtMost(0.05f)
                }
                lastNanos = frameTime
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(JungleNight)
    ) {
        // Atmospheric generated Maya jungle temple key-art backdrop
        Image(
            painter = painterResource(id = R.drawable.img_temple_backdrop_1795780563099),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle atmospheric fireflies & readability gradient overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        JungleNight.copy(alpha = 0.72f),
                        JungleDeep.copy(alpha = 0.35f),
                        JungleNight.copy(alpha = 0.88f)
                    )
                )
            )
            for (i in 0 until 16) {
                val fx = ((i * 0.173f + sin(animTime * 0.45f + i) * 0.06f) % 1f + 1f) % 1f
                val fy = ((i * 0.237f - animTime * 0.025f + cos(animTime * 0.6f + i) * 0.04f) % 1f + 1f) % 1f
                val glow = 0.35f + 0.65f * ((sin(animTime * 2.3f + i * 1.4f) + 1f) * 0.5f)
                val color = if (i % 3 == 0) TempleGoldBright else BrightTurquoise
                drawCircle(
                    color = color.copy(alpha = 0.55f * glow),
                    radius = (3f + (i % 3) * 2.2f),
                    center = Offset(fx * size.width, fy * size.height)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Utility Cluster
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GoldBalancePill(gold = profile.gold)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SyncStatusChip(
                        syncState = syncState,
                        onClick = {
                            if (isSignedIn) onSyncNow() else showAuthModal = true
                        }
                    )
                    IconButton(
                        onClick = { onToggleMusic(!profile.musicEnabled) },
                        modifier = Modifier
                            .testTag("toggle_music_btn")
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(JungleNight.copy(alpha = 0.78f))
                            .border(1.dp, TempleMossBorder, CircleShape)
                    ) {
                        Icon(
                            imageVector = if (profile.musicEnabled) Icons.Filled.MusicNote else Icons.Filled.MusicOff,
                            contentDescription = strings.musicLabel,
                            tint = if (profile.musicEnabled) TempleGold else ParchmentMuted
                        )
                    }
                    IconButton(
                        onClick = { showSettings = true },
                        modifier = Modifier
                            .testTag("open_settings_btn")
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(JungleNight.copy(alpha = 0.78f))
                            .border(1.dp, TempleMossBorder, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = strings.settings,
                            tint = IvoryText
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Instant 4-Language Switcher (AZ | RU | EN | TR)
            LanguageSelectorRow(
                selected = AppLanguage.fromCode(profile.languageCode),
                onSelect = onSelectLanguage
            )

            Spacer(Modifier.height(22.dp))

            // Sculpted Hero Centerpiece: Live Equipped Totem + Title Lockup
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(TempleGold.copy(alpha = 0.25f), JungleNight.copy(alpha = 0.6f))
                        )
                    )
                    .border(1.5.dp, TempleGold.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                TurretPreviewCanvas(
                    skin = TurretSkin.fromId(profile.equippedTurretSkin),
                    modifier = Modifier.size(100.dp)
                )
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = strings.appTitle,
                style = MaterialTheme.typography.displayLarge,
                color = TempleGoldBright,
                textAlign = TextAlign.Center
            )
            Text(
                text = strings.appSubtitle,
                style = MaterialTheme.typography.titleMedium,
                color = VividEmerald,
                textAlign = TextAlign.Center
            )

            AnimatedVisibility(visible = bannerMessage != null) {
                bannerMessage?.let { msg ->
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(VividEmerald.copy(alpha = 0.2f))
                            .border(1.dp, VividEmerald, RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(text = msg, style = MaterialTheme.typography.bodyMedium, color = IvoryText)
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            // Primary Action Stack
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GoldActionButton(
                    text = strings.playCampaign,
                    icon = Icons.Filled.PlayArrow,
                    onClick = onPlayCampaign,
                    modifier = Modifier.fillMaxWidth(),
                    testTagName = "play_campaign_btn"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SecondaryTempleButton(
                        text = strings.liveDuel,
                        icon = Icons.Filled.Groups,
                        accentColor = RadiantRuby,
                        onClick = onOpenDuel,
                        modifier = Modifier.weight(1f),
                        testTagName = "open_duel_btn"
                    )
                    SecondaryTempleButton(
                        text = strings.shop,
                        icon = Icons.Filled.ShoppingBag,
                        accentColor = TempleGold,
                        onClick = onOpenShop,
                        modifier = Modifier.weight(1f),
                        testTagName = "open_shop_btn"
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SecondaryTempleButton(
                        text = strings.leaderboard,
                        icon = Icons.Filled.EmojiEvents,
                        accentColor = BrightTurquoise,
                        onClick = onOpenLeaderboard,
                        modifier = Modifier.weight(1f),
                        testTagName = "open_leaderboard_btn"
                    )
                    SecondaryTempleButton(
                        text = if (canClaimDaily) strings.dailyGift else strings.dailyGiftClaimed,
                        icon = Icons.Filled.CardGiftcard,
                        accentColor = VividEmerald,
                        enabled = canClaimDaily,
                        onClick = {
                            onClaimDaily()
                            bannerMessage = strings.dailyGiftReward
                        },
                        modifier = Modifier.weight(1f),
                        testTagName = "daily_gift_btn"
                    )
                }

                if (!isSignedIn) {
                    TempleCard(
                        borderColor = TempleGold.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAuthModal = true }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = strings.authWelcomeSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ParchmentMuted
                            )
                            GoogleSignInTempleButton(
                                onAuthSuccess = {
                                    bannerMessage = strings.cloudSynced
                                    onAuthSuccess()
                                },
                                onAuthError = { err -> bannerMessage = err }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = strings.aimHint,
                style = MaterialTheme.typography.labelSmall,
                color = ParchmentMuted.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showSettings) {
        SettingsDialog(
            profile = profile,
            isSignedIn = isSignedIn,
            onDismiss = { showSettings = false },
            onSelectLanguage = onSelectLanguage,
            onToggleMusic = onToggleMusic,
            onToggleSfx = onToggleSfx,
            onUpdateName = onUpdateName,
            onSyncNow = onSyncNow,
            onAuthSuccess = {
                showSettings = false
                onAuthSuccess()
            },
            onSignOut = {
                showSettings = false
                onSignOut()
            }
        )
    }

    if (showAuthModal) {
        AlertDialog(
            onDismissRequest = { showAuthModal = false },
            containerColor = TempleStone,
            title = {
                Text(
                    text = strings.authWelcomeTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TempleGoldBright
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.authWelcomeSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = IvoryText
                    )
                    Text("• ${strings.authBenefitSync}", style = MaterialTheme.typography.bodyMedium, color = VividEmerald)
                    Text("• ${strings.authBenefitDuel}", style = MaterialTheme.typography.bodyMedium, color = BrightTurquoise)
                    Text("• ${strings.authBenefitBoard}", style = MaterialTheme.typography.bodyMedium, color = TempleGold)
                    Spacer(Modifier.height(4.dp))
                    GoogleSignInTempleButton(
                        onAuthSuccess = {
                            showAuthModal = false
                            onAuthSuccess()
                        },
                        onAuthError = { err ->
                            bannerMessage = err
                            showAuthModal = false
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAuthModal = false }) {
                    Text(strings.playOffline, color = ParchmentMuted)
                }
            }
        )
    }
}

@Composable
private fun SettingsDialog(
    profile: PlayerProfileEntity,
    isSignedIn: Boolean,
    onDismiss: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onToggleSfx: (Boolean) -> Unit,
    onUpdateName: (String) -> Unit,
    onSyncNow: () -> Unit,
    onAuthSuccess: () -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalStrings.current
    var nameInput by remember(profile.displayName) { mutableStateOf(profile.displayName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TempleStone,
        title = {
            Text(
                text = strings.settings,
                style = MaterialTheme.typography.headlineMedium,
                color = TempleGoldBright
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(strings.languageLabel, style = MaterialTheme.typography.labelLarge, color = ParchmentMuted)
                LanguageSelectorRow(
                    selected = AppLanguage.fromCode(profile.languageCode),
                    onSelect = onSelectLanguage
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.MusicNote, contentDescription = null, tint = TempleGold)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.musicLabel, color = IvoryText)
                    }
                    Switch(
                        checked = profile.musicEnabled,
                        onCheckedChange = onToggleMusic,
                        colors = SwitchDefaults.colors(checkedTrackColor = VividEmerald)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (profile.sfxEnabled) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                            contentDescription = null,
                            tint = BrightTurquoise
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(strings.sfxLabel, color = IvoryText)
                    }
                    Switch(
                        checked = profile.sfxEnabled,
                        onCheckedChange = onToggleSfx,
                        colors = SwitchDefaults.colors(checkedTrackColor = VividEmerald)
                    )
                }

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { if (it.length <= 32) nameInput = it },
                    label = { Text(strings.playerNameLabel) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TempleGold,
                        unfocusedBorderColor = TempleMossBorder,
                        focusedTextColor = IvoryText,
                        unfocusedTextColor = IvoryText
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SecondaryTempleButton(
                        text = strings.saveName,
                        onClick = { onUpdateName(nameInput) },
                        accentColor = TempleGold,
                        modifier = Modifier.weight(1f)
                    )
                    if (isSignedIn) {
                        SecondaryTempleButton(
                            text = strings.syncNow,
                            icon = Icons.Filled.CloudSync,
                            onClick = onSyncNow,
                            accentColor = VividEmerald,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (isSignedIn) {
                    TextButton(
                        onClick = onSignOut,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(strings.signOut, color = RadiantRuby)
                    }
                } else {
                    GoogleSignInTempleButton(
                        onAuthSuccess = onAuthSuccess,
                        onAuthError = {}
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.back, color = TempleGoldBright)
            }
        }
    )
}
