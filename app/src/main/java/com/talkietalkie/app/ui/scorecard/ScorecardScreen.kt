package com.talkietalkie.app.ui.scorecard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talkietalkie.app.data.db.AttemptWithMistakes
import com.talkietalkie.app.data.db.MistakeEntity
import com.talkietalkie.app.domain.VoiceCoachPhase
import com.talkietalkie.app.domain.VoiceCoachUiState
import com.talkietalkie.app.ui.theme.TalkieColors
import kotlinx.serialization.json.Json

@Composable
fun ScorecardScreen(
    attemptWithMistakes: AttemptWithMistakes?,
    voiceCoachState: VoiceCoachUiState,
    autoPlayVoiceFeedback: Boolean,
    helpLanguageLabel: String,
    onPlayVoiceFeedback: (AttemptWithMistakes) -> Unit,
    onStopVoiceFeedback: () -> Unit,
    onTryAgainNewStart: ((AttemptWithMistakes) -> Unit)? = null,
    onBack: () -> Unit,
    onToggleMistakeMastered: (Long, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val json = remember { Json { ignoreUnknownKeys = true } }
    var triggeredAutoPlay by remember(attemptWithMistakes?.attempt?.id) { mutableStateOf(false) }

    LaunchedEffect(attemptWithMistakes?.attempt?.id, autoPlayVoiceFeedback) {
        val data = attemptWithMistakes
        if (autoPlayVoiceFeedback && data != null && !triggeredAutoPlay && data.attempt.learnerTurns > 0) {
            triggeredAutoPlay = true
            onPlayVoiceFeedback(data)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TalkieColors.Background)
            .systemBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                onStopVoiceFeedback()
                onBack()
            }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = TalkieColors.TextPrimary
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Talk Scorecard",
                style = MaterialTheme.typography.titleLarge,
                color = TalkieColors.TextPrimary
            )
        }

        if (attemptWithMistakes == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Loading scorecard...", color = TalkieColors.TextSecondary)
            }
            return
        }

        val attempt = attemptWithMistakes.attempt
        val mistakes = attemptWithMistakes.mistakes
        val phrasesUsed = remember(attempt.phrasesUsedJson) {
            runCatching { json.decodeFromString<List<String>>(attempt.phrasesUsedJson) }.getOrDefault(emptyList())
        }
        val targetPhrases = remember(attempt.targetPhrasesJson) {
            runCatching { json.decodeFromString<List<String>>(attempt.targetPhrasesJson) }.getOrDefault(emptyList())
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero score card
            item {
                ScoreHeroCard(
                    title = attempt.title,
                    score = attempt.score,
                    goalCompleted = attempt.goalCompleted,
                    durationSeconds = attempt.durationSeconds,
                    learnerTurns = attempt.learnerTurns,
                    strength = attempt.strength
                )
            }

            // Spoken Voice Coach Feedback card (Marathi / Hindi / Simple English)
            if (attempt.learnerTurns > 0) {
                item {
                    VoiceCoachSummaryCard(
                        coachState = voiceCoachState,
                        helpLanguageLabel = helpLanguageLabel,
                        onPlay = { onPlayVoiceFeedback(attemptWithMistakes) },
                        onStop = onStopVoiceFeedback
                    )
                }
            }

            // Target phrases checklist (for demo scenarios)
            if (targetPhrases.isNotEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = TalkieColors.Surface,
                        border = BorderStroke(1.dp, TalkieColors.BorderLight)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Target Phrases (${phrasesUsed.size}/${targetPhrases.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = TalkieColors.TextPrimary
                            )
                            targetPhrases.forEach { target ->
                                val used = phrasesUsed.any {
                                    it.contains(target, ignoreCase = true) ||
                                        target.contains(it, ignoreCase = true)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (used) Icons.Rounded.CheckCircle else Icons.Rounded.CheckCircleOutline,
                                        contentDescription = null,
                                        tint = if (used) TalkieColors.EmeraldSuccess else TalkieColors.TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = target,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (used) TalkieColors.TextPrimary else TalkieColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Mistakes section header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Mistakes & Better English (${mistakes.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = TalkieColors.TextPrimary
                    )
                }
            }

            if (mistakes.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = TalkieColors.EmeraldSoft,
                        border = BorderStroke(1.dp, TalkieColors.EmeraldSuccess.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TaskAlt,
                                contentDescription = null,
                                tint = TalkieColors.EmeraldSuccess,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (attempt.learnerTurns > 0) "Clean speaking!" else "Short session",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TalkieColors.EmeraldSuccess
                                )
                                Text(
                                    text = if (attempt.learnerTurns > 0) {
                                        "No grammar mistakes were logged in this talk. Keep practicing!"
                                    } else {
                                        "Speak for a few turns next time to receive detailed feedback."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TalkieColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            } else {
                items(mistakes, key = { it.id }) { mistake ->
                    MistakeReviewCard(
                        mistake = mistake,
                        onToggleMastered = { checked ->
                            onToggleMistakeMastered(mistake.id, checked)
                        }
                    )
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (onTryAgainNewStart != null) {
                        OutlinedButton(
                            onClick = {
                                onStopVoiceFeedback()
                                onTryAgainNewStart(attemptWithMistakes)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("New Start")
                        }
                    }
                    Button(
                        onClick = {
                            onStopVoiceFeedback()
                            onBack()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TalkieColors.IndigoPrimary)
                    ) {
                        Text("Done", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun VoiceCoachSummaryCard(
    coachState: VoiceCoachUiState,
    helpLanguageLabel: String,
    onPlay: () -> Unit,
    onStop: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = TalkieColors.IndigoSoft,
        border = BorderStroke(1.dp, TalkieColors.IndigoPrimary.copy(alpha = 0.22f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    when (coachState.phase) {
                        VoiceCoachPhase.PREPARING -> CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                            color = TalkieColors.IndigoPrimary
                        )
                        VoiceCoachPhase.SPEAKING -> Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = TalkieColors.IndigoPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        else -> Icon(
                            imageVector = Icons.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = TalkieColors.IndigoPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Voice Coach Focus Tip ($helpLanguageLabel)",
                            style = MaterialTheme.typography.labelLarge,
                            color = TalkieColors.IndigoDeep
                        )
                        Text(
                            text = when (coachState.phase) {
                                VoiceCoachPhase.PREPARING -> "Preparing voice summary..."
                                VoiceCoachPhase.SPEAKING -> "Speaking your focus areas..."
                                VoiceCoachPhase.DONE -> "Summary complete"
                                VoiceCoachPhase.ERROR -> coachState.errorMessage ?: "Could not play audio tip"
                                VoiceCoachPhase.IDLE -> "Hear what to focus on next"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TalkieColors.TextSecondary
                        )
                    }
                }

                when (coachState.phase) {
                    VoiceCoachPhase.PREPARING, VoiceCoachPhase.SPEAKING -> {
                        TextButton(onClick = onStop) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "Stop",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Stop")
                        }
                    }
                    else -> {
                        TextButton(onClick = onPlay) {
                            Text(if (coachState.phase == VoiceCoachPhase.DONE) "Replay" else "Play")
                        }
                    }
                }
            }

            if (coachState.caption.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.78f)
                ) {
                    Text(
                        text = coachState.caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TalkieColors.TextPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ScoreHeroCard(
    title: String,
    score: Int?,
    goalCompleted: Boolean?,
    durationSeconds: Int,
    learnerTurns: Int,
    strength: String?
) {
    val progress by animateFloatAsState(
        targetValue = ((score ?: 0).coerceIn(0, 100)) / 100f,
        animationSpec = tween(durationMillis = 700),
        label = "scoreRing"
    )
    val ringColor = when {
        score == null -> TalkieColors.TextSecondary
        score >= 75 -> TalkieColors.EmeraldSuccess
        score >= 50 -> TalkieColors.AmberWarn
        else -> TalkieColors.CoralAccent
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = TalkieColors.Surface,
        border = BorderStroke(1.dp, TalkieColors.BorderLight)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TalkieColors.TextPrimary
            )
            Spacer(Modifier.height(16.dp))

            Box(
                modifier = Modifier.size(128.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = TalkieColors.SurfaceMuted,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = score?.toString() ?: "--",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TalkieColors.TextPrimary
                    )
                    Text(
                        text = if (score != null) "Lesson score" else "No score",
                        style = MaterialTheme.typography.labelSmall,
                        color = TalkieColors.TextSecondary
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = TalkieColors.SurfaceMuted
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = TalkieColors.TextSecondary
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${durationSeconds}s · $learnerTurns turns",
                            style = MaterialTheme.typography.labelSmall,
                            color = TalkieColors.TextSecondary
                        )
                    }
                }

                if (goalCompleted == true) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = TalkieColors.EmeraldSoft
                    ) {
                        Text(
                            text = "Goal Completed",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = TalkieColors.EmeraldSuccess,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (!strength.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = TalkieColors.IndigoSoft
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = TalkieColors.IndigoPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = strength,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TalkieColors.IndigoDeep
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MistakeReviewCard(
    mistake: MistakeEntity,
    onToggleMastered: (Boolean) -> Unit
) {
    val typeLabel = remember(mistake.type) {
        if (mistake.type == "politeness") "Polite Tip"
        else mistake.type.replace("_", " ").replaceFirstChar { it.uppercase() }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = TalkieColors.Surface,
        border = BorderStroke(
            1.dp,
            if (mistake.mastered) TalkieColors.EmeraldSuccess.copy(alpha = 0.35f) else TalkieColors.BorderLight
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (mistake.type == "politeness") TalkieColors.IndigoSoft else TalkieColors.CoralSoft
                ) {
                    Text(
                        text = typeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (mistake.type == "politeness") TalkieColors.IndigoDeep else Color(0xFF9A3412),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (mistake.mastered) "Mastered" else "Got it",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (mistake.mastered) TalkieColors.EmeraldSuccess else TalkieColors.TextSecondary
                    )
                    Checkbox(
                        checked = mistake.mastered,
                        onCheckedChange = onToggleMastered
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = TalkieColors.RoseSoft
            ) {
                Text(
                    text = "You said: \"${mistake.said}\"",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        textDecoration = TextDecoration.LineThrough
                    ),
                    color = TalkieColors.RoseError,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            Spacer(Modifier.height(6.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = TalkieColors.EmeraldSoft
            ) {
                Text(
                    text = "Better: \"${mistake.better}\"",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = TalkieColors.EmeraldSuccess,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            if (mistake.hint.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = mistake.hint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TalkieColors.TextSecondary
                )
            }
        }
    }
}
