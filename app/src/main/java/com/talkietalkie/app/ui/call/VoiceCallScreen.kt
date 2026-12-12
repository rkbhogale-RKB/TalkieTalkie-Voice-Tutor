package com.talkietalkie.app.ui.call

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SubtitlesOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.talkietalkie.app.domain.CallPhase
import com.talkietalkie.app.domain.CallUiState
import com.talkietalkie.app.domain.TranscriptLine
import com.talkietalkie.app.ui.theme.TalkieColors

@Composable
fun VoiceCallScreen(
    state: CallUiState,
    onToggleMute: () -> Unit,
    onToggleTranscript: () -> Unit,
    onEndCall: () -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissError: () -> Unit
) {
    val activeAudioLevel = when (state.phase) {
        CallPhase.AI_SPEAKING -> state.speakerLevel
        CallPhase.LISTENING -> if (state.isMuted) 0f else state.micLevel
        else -> 0f
    }
    val orbScale by animateFloatAsState(
        targetValue = 1f + (activeAudioLevel * 0.28f),
        animationSpec = tween(durationMillis = 120),
        label = "orbScale"
    )
    val haloScale by animateFloatAsState(
        targetValue = 1.05f + (activeAudioLevel * 0.45f),
        animationSpec = tween(durationMillis = 140),
        label = "haloScale"
    )

    val listState = rememberLazyListState()
    LaunchedEffect(state.transcript.size) {
        if (state.transcript.isNotEmpty()) {
            listState.animateScrollToItem(state.transcript.lastIndex)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1E1B4B),
                        Color(0xFF312E81),
                        Color(0xFF1E293B)
                    )
                )
            )
            .systemBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top session info
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.sessionTitle.ifBlank { "Live Talk" },
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = buildString {
                            append("with ${state.persona} · Help: ${state.helpLanguageLabel}")
                            if (state.activeModelLabel.isNotBlank()) {
                                append(" · ${state.activeModelLabel}")
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.mistakeCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = TalkieColors.CoralAccent.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, TalkieColors.CoralAccent.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "${state.mistakeCount} tips",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFFDBA74),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = formatDuration(state.elapsedSeconds),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            // Voice visualizer orb (character-free design)
            Box(
                modifier = Modifier.size(180.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(164.dp)
                        .scale(haloScale)
                        .background(
                            color = when (state.phase) {
                                CallPhase.AI_SPEAKING -> Color(0xFF818CF8).copy(alpha = 0.24f)
                                CallPhase.LISTENING -> TalkieColors.EmeraldSuccess.copy(alpha = 0.22f)
                                else -> Color.White.copy(alpha = 0.12f)
                            },
                            shape = CircleShape
                        )
                )

                Surface(
                    modifier = Modifier
                        .size(124.dp)
                        .scale(orbScale),
                    shape = CircleShape,
                    color = when (state.phase) {
                        CallPhase.AI_SPEAKING -> TalkieColors.IndigoPrimary
                        CallPhase.LISTENING -> if (state.isMuted) Color(0xFF475569) else TalkieColors.EmeraldSuccess
                        CallPhase.ERROR -> TalkieColors.RoseError
                        else -> Color(0xFF4338CA)
                    },
                    shadowElevation = 12.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        when (state.phase) {
                            CallPhase.CONNECTING, CallPhase.PREPARING_SCORECARD -> {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = if (state.isMuted && state.phase == CallPhase.LISTENING) {
                                        Icons.Rounded.MicOff
                                    } else {
                                        Icons.Rounded.GraphicEq
                                    },
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(46.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            val phaseLabel = state.statusBanner ?: when (state.phase) {
                CallPhase.CONNECTING -> "Connecting to Gemini 4 Live..."
                CallPhase.LISTENING -> if (state.isMuted) "Mic muted · Tap mic to speak" else "Listening · Speak in English"
                CallPhase.AI_SPEAKING -> "${state.persona} is speaking..."
                CallPhase.PREPARING_SCORECARD -> "Preparing your scorecard..."
                CallPhase.ERROR -> state.errorMessage ?: "Connection error"
                CallPhase.FINISHED, CallPhase.IDLE -> ""
            }

            Text(
                text = phaseLabel,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(16.dp))

            if (state.phase == CallPhase.ERROR) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = TalkieColors.RoseSoft
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = state.errorMessage ?: "Could not connect to Gemini Live.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TalkieColors.RoseError,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(onClick = onDismissError) {
                                Text("Back")
                            }
                            TextButton(onClick = onOpenSettings) {
                                Text("Settings")
                            }
                            Button(onClick = onRetry) {
                                Text("Retry")
                            }
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
            } else {
                // Live transcript area
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    androidx.compose.animation.AnimatedVisibility(visible = state.showTranscript) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(22.dp),
                            color = Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                        ) {
                            if (state.transcript.isEmpty()) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Live captions will appear here as you speak...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.55f),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(24.dp)
                                    )
                                }
                            } else {
                                LazyColumn(
                                    state = listState,
                                    contentPadding = PaddingValues(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(state.transcript, key = { it.id }) { line ->
                                        TranscriptBubble(line = line)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Bottom call controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledIconButton(
                    onClick = onToggleMute,
                    enabled = state.phase == CallPhase.LISTENING || state.phase == CallPhase.AI_SPEAKING,
                    modifier = Modifier.size(58.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (state.isMuted) TalkieColors.AmberWarn else Color.White.copy(alpha = 0.16f),
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = if (state.isMuted) "Unmute" else "Mute"
                    )
                }

                FilledIconButton(
                    onClick = onEndCall,
                    enabled = state.phase != CallPhase.PREPARING_SCORECARD,
                    modifier = Modifier.size(70.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = TalkieColors.RoseError,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CallEnd,
                        contentDescription = "End Call",
                        modifier = Modifier.size(30.dp)
                    )
                }

                FilledIconButton(
                    onClick = onToggleTranscript,
                    modifier = Modifier.size(58.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.16f),
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = if (state.showTranscript) Icons.Rounded.Subtitles else Icons.Rounded.SubtitlesOff,
                        contentDescription = "Toggle Captions"
                    )
                }
            }
        }
    }
}

@Composable
private fun TranscriptBubble(line: TranscriptLine) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (line.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (line.isUser) TalkieColors.IndigoPrimary else Color.White.copy(alpha = 0.14f)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(
                    text = if (line.isUser) "You" else "Tutor",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.7f)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = line.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )
            }
        }
    }
}

private fun formatDuration(totalSeconds: Int): String {
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return "%02d:%02d".format(mins, secs)
}
