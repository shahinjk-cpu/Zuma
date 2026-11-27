package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.cloud.LeaderboardEntry
import com.example.data.local.PlayerProfileEntity
import com.example.i18n.LocalStrings
import com.example.ui.components.GoldActionButton
import com.example.ui.components.GoogleSignInTempleButton
import com.example.ui.components.SecondaryTempleButton
import com.example.ui.components.TempleCard
import com.example.ui.components.TempleTopBar
import com.example.ui.theme.BrightTurquoise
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
import com.example.viewmodel.UiState

@Composable
fun LeaderboardScreen(
    profile: PlayerProfileEntity,
    currentUserId: String?,
    leaderboardState: UiState<List<LeaderboardEntry>>,
    onAddFriend: (String, (Boolean) -> Unit) -> Unit,
    onChallengeFriend: (LeaderboardEntry) -> Unit,
    onAuthSuccess: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val strings = LocalStrings.current
    val clipboard = LocalClipboardManager.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Global, 1 = Friends
    var friendCodeInput by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(JungleDeep, JungleNight)))
            .safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TempleTopBar(
            title = strings.leaderboard,
            gold = profile.gold,
            onBack = onBack
        )

        if (currentUserId.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                TempleCard(
                    borderColor = TempleGold,
                    modifier = Modifier.widthIn(max = 460.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = TempleGoldBright,
                            modifier = Modifier.size(54.dp)
                        )
                        Text(
                            text = strings.authRequiredOnline,
                            style = MaterialTheme.typography.titleMedium,
                            color = IvoryText,
                            textAlign = TextAlign.Center
                        )
                        GoogleSignInTempleButton(
                            onAuthSuccess = onAuthSuccess,
                            onAuthError = { feedback = it to false }
                        )
                    }
                }
            }
            return
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(horizontal = 16.dp)
        ) {
            // Player's Friend Code Card
            TempleCard(
                borderColor = BrightTurquoise.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(strings.yourFriendCode, style = MaterialTheme.typography.labelSmall, color = ParchmentMuted)
                        Text(
                            text = profile.friendCode,
                            style = TabularNumberStyle.copy(
                                fontSize = MaterialTheme.typography.titleLarge.fontSize,
                                color = TempleGoldBright
                            )
                        )
                    }
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(profile.friendCode))
                            feedback = strings.codeCopied to true
                        },
                        modifier = Modifier
                            .testTag("copy_friend_code_btn")
                            .size(44.dp)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = strings.copyCode, tint = BrightTurquoise)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Global vs Friends Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0 to strings.globalTab, 1 to strings.friendsTab).forEach { (idx, title) ->
                    val active = selectedTab == idx
                    Box(
                        modifier = Modifier
                            .testTag("leaderboard_tab_$idx")
                            .weight(1f)
                            .defaultMinSize(minHeight = 44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) TempleGold else JungleNight.copy(alpha = 0.75f))
                            .border(1.dp, if (active) TempleGoldBright else TempleMossBorder, RoundedCornerShape(12.dp))
                            .clickable { selectedTab = idx }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) JungleNight else IvoryText
                        )
                    }
                }
            }

            if (selectedTab == 1) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = friendCodeInput,
                        onValueChange = { if (it.length <= 12) friendCodeInput = it.uppercase() },
                        placeholder = { Text(strings.enterFriendCode) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BrightTurquoise,
                            unfocusedBorderColor = TempleMossBorder,
                            focusedTextColor = IvoryText,
                            unfocusedTextColor = IvoryText
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("friend_code_input")
                    )
                    GoldActionButton(
                        text = strings.addFriend,
                        icon = Icons.Filled.PersonAdd,
                        onClick = {
                            onAddFriend(friendCodeInput) { ok ->
                                feedback = if (ok) {
                                    friendCodeInput = ""
                                    strings.friendAdded to true
                                } else {
                                    strings.friendNotFound to false
                                }
                            }
                        },
                        testTagName = "add_friend_btn"
                    )
                }
            }

            feedback?.let { (msg, ok) ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (ok) VividEmerald else RadiantRuby
                )
            }

            Spacer(Modifier.height(10.dp))

            when (leaderboardState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = TempleGold)
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(leaderboardState.message, color = RadiantRuby, textAlign = TextAlign.Center)
                    }
                }
                is UiState.Success -> {
                    val friendSet = remember(profile.friendUidsCsv, currentUserId) {
                        profile.friendUidSet() + currentUserId
                    }
                    val entries = remember(leaderboardState.data, selectedTab, friendSet) {
                        if (selectedTab == 0) leaderboardState.data.take(50)
                        else leaderboardState.data.filter { it.userId in friendSet }
                    }

                    if (entries.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (selectedTab == 0) strings.noLeaderboardYet else strings.noFriendsYet,
                                style = MaterialTheme.typography.bodyLarge,
                                color = ParchmentMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(entries, key = { _, item -> item.userId }) { index, entry ->
                                LeaderboardRowCard(
                                    rank = index + 1,
                                    entry = entry,
                                    isMe = entry.userId == currentUserId,
                                    onChallenge = { onChallengeFriend(entry) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardRowCard(
    rank: Int,
    entry: LeaderboardEntry,
    isMe: Boolean,
    onChallenge: () -> Unit
) {
    val strings = LocalStrings.current
    val rankColor = when (rank) {
        1 -> TempleGoldBright
        2 -> Color(0xFFD7E2E9)
        3 -> Color(0xFFDF8B49)
        else -> ParchmentMuted
    }

    TempleCard(
        borderColor = if (isMe) VividEmerald else TempleMossBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(rankColor.copy(alpha = 0.2f))
                    .border(1.dp, rankColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "#$rank",
                    style = TabularNumberStyle.copy(color = rankColor, fontSize = MaterialTheme.typography.labelMedium.fontSize)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isMe) "${entry.displayName} (${strings.youLabel})" else entry.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isMe) VividEmerald else IvoryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${strings.levelLabel} ${entry.highestLevel} · ★${entry.totalStars} · ${strings.duelWinsLabel}: ${entry.duelWins}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ParchmentMuted
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = entry.bestScore.toString(),
                    style = TabularNumberStyle.copy(
                        color = TempleGoldBright,
                        fontSize = MaterialTheme.typography.titleMedium.fontSize
                    )
                )
                if (!isMe) {
                    Spacer(Modifier.height(4.dp))
                    SecondaryTempleButton(
                        text = strings.challenge,
                        icon = Icons.Filled.SportsEsports,
                        accentColor = BrightTurquoise,
                        onClick = onChallenge,
                        modifier = Modifier.height(36.dp)
                    )
                }
            }
        }
    }
}
