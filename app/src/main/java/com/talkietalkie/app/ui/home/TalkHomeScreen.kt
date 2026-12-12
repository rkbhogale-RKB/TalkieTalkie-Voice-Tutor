package com.talkietalkie.app.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talkietalkie.app.data.prefs.UserPreferences
import com.talkietalkie.app.live.HelpLanguage
import com.talkietalkie.app.ui.theme.TalkieColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TalkHomeScreen(
    preferences: UserPreferences,
    totalTalks: Int,
    lastScore: Int?,
    onStartTalk: (topicPrompt: String?) -> Unit,
    onSelectHelpLanguage: (HelpLanguage) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "startTalkPulse")
    val outerScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.13f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "outerScale"
    )
    val midScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "midScale"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TalkieColors.Background)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "TalkieTalkie",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = TalkieColors.IndigoDeep
                    )
                )
                Text(
                    text = "Your live English buddy",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TalkieColors.TextSecondary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = TalkieColors.CoralSoft,
                    border = BorderStroke(1.dp, TalkieColors.CoralAccent.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = "Streak",
                            tint = TalkieColors.CoralAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${preferences.streakDays}d",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF9A3412)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = TalkieColors.Surface,
                    border = BorderStroke(1.dp, TalkieColors.BorderLight)
                ) {
                    IconButton(onClick = onOpenSettings, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = TalkieColors.TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Quick Help Language selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Help in: ",
                style = MaterialTheme.typography.labelLarge,
                color = TalkieColors.TextSecondary
            )
            Spacer(Modifier.width(6.dp))
            HelpLanguage.entries.forEach { lang ->
                val selected = preferences.helpLanguage == lang
                FilterChip(
                    selected = selected,
                    onClick = { onSelectHelpLanguage(lang) },
                    label = { Text(lang.shortLabel) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TalkieColors.IndigoSoft,
                        selectedLabelColor = TalkieColors.IndigoDeep
                    ),
                    modifier = Modifier.padding(horizontal = 3.dp)
                )
            }
        }

        if (!preferences.hasApiKey) {
            Spacer(Modifier.height(10.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenSettings),
                shape = RoundedCornerShape(16.dp),
                color = TalkieColors.AmberSoft,
                border = BorderStroke(1.dp, TalkieColors.AmberWarn.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = TalkieColors.AmberWarn
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Add Gemini API Key to go live",
                            style = MaterialTheme.typography.labelLarge,
                            color = TalkieColors.TextPrimary
                        )
                        Text(
                            text = "Tap here to paste your Google AI Studio key",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TalkieColors.TextSecondary
                        )
                    }
                }
            }
        }

        // Center hero: Start Talk button right in the middle!
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(214.dp)
                            .scale(outerScale)
                            .background(
                                TalkieColors.IndigoPrimary.copy(alpha = 0.08f),
                                CircleShape
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(182.dp)
                            .scale(midScale)
                            .background(
                                TalkieColors.IndigoPrimary.copy(alpha = 0.14f),
                                CircleShape
                            )
                    )
                    Surface(
                        modifier = Modifier
                            .size(154.dp)
                            .clip(CircleShape)
                            .clickable { onStartTalk(null) },
                        shape = CircleShape,
                        shadowElevation = 14.dp,
                        color = Color.Transparent
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            TalkieColors.IndigoPrimary,
                                            Color(0xFF6366F1)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "Start Talk",
                                    tint = Color.White,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Start Talk",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 19.sp
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))

                Text(
                    text = "Tap the mic and start speaking",
                    style = MaterialTheme.typography.titleMedium,
                    color = TalkieColors.TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Get gentle corrections & a scorecard after every talk",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TalkieColors.TextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(20.dp))

                // Quick topic starter chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val quickTopics = listOf(
                        "My Day" to "How my day went",
                        "Weekend Plans" to "My weekend plans",
                        "Work & Study" to "What I do for work or study",
                        "Hobbies" to "My favourite hobbies and food"
                    )
                    quickTopics.forEach { (label, prompt) ->
                        AssistChip(
                            onClick = { onStartTalk(prompt) },
                            label = { Text(label) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = TalkieColors.IndigoPrimary
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = TalkieColors.Surface,
                                labelColor = TalkieColors.TextPrimary
                            ),
                            border = BorderStroke(1.dp, TalkieColors.BorderLight)
                        )
                    }
                }
            }
        }

        // Bottom summary strip
        if (totalTalks > 0) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = TalkieColors.Surface,
                border = BorderStroke(1.dp, TalkieColors.BorderLight)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$totalTalks ${if (totalTalks == 1) "talk" else "talks"} completed",
                        style = MaterialTheme.typography.labelLarge,
                        color = TalkieColors.TextPrimary
                    )
                    lastScore?.let { score ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = TalkieColors.EmeraldSoft
                        ) {
                            Text(
                                text = "Last score: $score/100",
                                style = MaterialTheme.typography.labelLarge,
                                color = TalkieColors.EmeraldSuccess,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
