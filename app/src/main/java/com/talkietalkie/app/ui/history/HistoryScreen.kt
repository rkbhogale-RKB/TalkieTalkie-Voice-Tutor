package com.talkietalkie.app.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.talkietalkie.app.data.db.AttemptWithMistakes
import com.talkietalkie.app.data.db.MistakeEntity
import com.talkietalkie.app.ui.scorecard.MistakeReviewCard
import com.talkietalkie.app.ui.theme.TalkieColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    attempts: List<AttemptWithMistakes>,
    unmasteredMistakes: List<MistakeEntity>,
    onOpenScorecard: (String) -> Unit,
    onToggleMistakeMastered: (Long, Boolean) -> Unit,
    onDeleteAttempt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSegment by remember { mutableIntStateOf(0) } // 0 = Talks, 1 = Mistakes
    val scores = attempts.mapNotNull { it.attempt.score }
    val avgScore = if (scores.isNotEmpty()) scores.average().toInt() else null

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TalkieColors.Background)
    ) {
        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = TalkieColors.IndigoPrimary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "History & Scorecards",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TalkieColors.TextPrimary
                )
            }
            Spacer(Modifier.height(12.dp))

            // Stats row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatPill(
                    label = "Talks",
                    value = attempts.size.toString(),
                    modifier = Modifier.weight(1f)
                )
                StatPill(
                    label = "Avg Score",
                    value = avgScore?.let { "$it/100" } ?: "--",
                    modifier = Modifier.weight(1f)
                )
                StatPill(
                    label = "To Review",
                    value = unmasteredMistakes.size.toString(),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedSegment == 0,
                    onClick = { selectedSegment = 0 },
                    label = { Text("Past Talks (${attempts.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TalkieColors.IndigoSoft,
                        selectedLabelColor = TalkieColors.IndigoDeep
                    )
                )
                FilterChip(
                    selected = selectedSegment == 1,
                    onClick = { selectedSegment = 1 },
                    label = { Text("Mistake Bank (${unmasteredMistakes.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TalkieColors.CoralSoft,
                        selectedLabelColor = Color(0xFF9A3412)
                    )
                )
            }
        }

        if (selectedSegment == 0) {
            if (attempts.isEmpty()) {
                EmptyHistoryState(
                    title = "No talks saved yet",
                    subtitle = "Tap Start Talk on the Talk tab to practice English and save your first scorecard here."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(attempts, key = { it.attempt.id }) { item ->
                        AttemptHistoryCard(
                            item = item,
                            onClick = { onOpenScorecard(item.attempt.id) },
                            onDelete = { onDeleteAttempt(item.attempt.id) }
                        )
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        } else {
            if (unmasteredMistakes.isEmpty()) {
                EmptyHistoryState(
                    title = "No unmastered mistakes!",
                    subtitle = "Any mistakes spotted during your talks will appear here for quick offline review."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(unmasteredMistakes, key = { it.id }) { mistake ->
                        MistakeReviewCard(
                            mistake = mistake,
                            onToggleMastered = { mastered ->
                                onToggleMistakeMastered(mistake.id, mastered)
                            }
                        )
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = TalkieColors.Surface,
        border = BorderStroke(1.dp, TalkieColors.BorderLight)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = TalkieColors.TextPrimary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TalkieColors.TextSecondary
            )
        }
    }
}

@Composable
private fun AttemptHistoryCard(
    item: AttemptWithMistakes,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val attempt = item.attempt
    val dateLabel = remember(attempt.startedAt) {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(attempt.startedAt))
    }
    val score = attempt.score
    val scoreBg = when {
        score == null -> TalkieColors.SurfaceMuted
        score >= 75 -> TalkieColors.EmeraldSoft
        score >= 50 -> TalkieColors.AmberSoft
        else -> TalkieColors.CoralSoft
    }
    val scoreFg = when {
        score == null -> TalkieColors.TextSecondary
        score >= 75 -> TalkieColors.EmeraldSuccess
        score >= 50 -> TalkieColors.AmberWarn
        else -> Color(0xFF9A3412)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = TalkieColors.Surface,
        border = BorderStroke(1.dp, TalkieColors.BorderLight)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = scoreBg,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = score?.toString() ?: "--",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = scoreFg
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attempt.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TalkieColors.TextPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$dateLabel · ${item.mistakes.size} ${if (item.mistakes.size == 1) "mistake" else "mistakes"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TalkieColors.TextSecondary
                )
            }

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete",
                    tint = TalkieColors.TextSecondary
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "View Scorecard",
                tint = TalkieColors.TextSecondary
            )
        }
    }
}

@Composable
private fun EmptyHistoryState(
    title: String,
    subtitle: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TalkieColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TalkieColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
