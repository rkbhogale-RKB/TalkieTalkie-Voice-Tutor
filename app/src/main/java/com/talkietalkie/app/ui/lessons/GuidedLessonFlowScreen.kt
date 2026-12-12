package com.talkietalkie.app.ui.lessons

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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.talkietalkie.app.data.lessons.DialogueLine
import com.talkietalkie.app.data.lessons.GuidedLesson
import com.talkietalkie.app.data.lessons.LessonConcept
import com.talkietalkie.app.domain.LessonAudioPhase
import com.talkietalkie.app.domain.LessonAudioUiState
import com.talkietalkie.app.live.HelpLanguage
import com.talkietalkie.app.ui.theme.TalkieColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun GuidedLessonFlowScreen(
    lesson: GuidedLesson,
    helpLanguage: HelpLanguage,
    audioState: LessonAudioUiState,
    onPlayLine: (lineIndex: Int, onFinished: () -> Unit) -> Unit,
    onStopAudio: () -> Unit,
    onReleaseAudio: () -> Unit,
    onPracticeLive: (GuidedLesson) -> Unit,
    onBack: () -> Unit
) {
    var currentStep by remember(lesson.id) { mutableIntStateOf(1) } // 1 = Concept, 2 = Demo Chat, 3 = Practice
    var revealedCount by remember(lesson.id) { mutableIntStateOf(1) }
    var activeLineIndex by remember(lesson.id) { mutableIntStateOf(0) }
    var autoPlay by remember(lesson.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    DisposableEffect(lesson.id) {
        onDispose { onReleaseAudio() }
    }

    fun playLineAt(index: Int) {
        if (index !in lesson.dialogue.indices) return
        activeLineIndex = index
        onPlayLine(index) {
            if (autoPlay && currentStep == 2 && index + 1 < lesson.dialogue.size) {
                scope.launch {
                    delay(1100L)
                    if (autoPlay && currentStep == 2) {
                        val nextIdx = index + 1
                        if (revealedCount <= nextIdx) {
                            revealedCount = nextIdx + 1
                        }
                        playLineAt(nextIdx)
                    }
                }
            } else if (index + 1 >= lesson.dialogue.size) {
                autoPlay = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TalkieColors.Background)
            .systemBarsPadding()
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                autoPlay = false
                onReleaseAudio()
                onBack()
            }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = TalkieColors.TextPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = lesson.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TalkieColors.TextPrimary
                )
                Text(
                    text = "${lesson.level} · ${lesson.topic} · Help: ${helpLanguage.shortLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TalkieColors.TextSecondary
                )
            }
        }

        // 3-Step progress indicator
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StepPill(
                stepNumber = 1,
                label = "Understand",
                active = currentStep == 1,
                done = currentStep > 1,
                onClick = {
                    autoPlay = false
                    onStopAudio()
                    currentStep = 1
                },
                modifier = Modifier.weight(1f)
            )
            StepPill(
                stepNumber = 2,
                label = "Listen",
                active = currentStep == 2,
                done = currentStep > 2,
                onClick = { currentStep = 2 },
                modifier = Modifier.weight(1f)
            )
            StepPill(
                stepNumber = 3,
                label = "Practice",
                active = currentStep == 3,
                done = false,
                onClick = {
                    autoPlay = false
                    onStopAudio()
                    currentStep = 3
                },
                modifier = Modifier.weight(1f)
            )
        }

        when (currentStep) {
            1 -> Step1ConceptsView(
                concepts = lesson.concepts,
                helpLanguage = helpLanguage,
                onNext = {
                    currentStep = 2
                    revealedCount = 1
                    activeLineIndex = 0
                },
                modifier = Modifier.weight(1f)
            )

            2 -> Step2DialogueView(
                lesson = lesson,
                helpLanguage = helpLanguage,
                revealedCount = revealedCount,
                activeLineIndex = activeLineIndex,
                audioState = audioState,
                autoPlay = autoPlay,
                onToggleAutoPlay = { next ->
                    autoPlay = next
                    if (next) {
                        playLineAt(activeLineIndex)
                    } else {
                        onStopAudio()
                    }
                },
                onTapLine = { idx ->
                    autoPlay = false
                    playLineAt(idx)
                },
                onNextLineOrFinish = {
                    autoPlay = false
                    if (revealedCount < lesson.dialogue.size) {
                        val nextIdx = revealedCount
                        revealedCount++
                        playLineAt(nextIdx)
                    } else {
                        onStopAudio()
                        currentStep = 3
                    }
                },
                modifier = Modifier.weight(1f)
            )

            else -> Step3PracticeView(
                lesson = lesson,
                onPracticeLive = {
                    onReleaseAudio()
                    onPracticeLive(lesson)
                },
                onReplayLesson = {
                    currentStep = 2
                    revealedCount = 1
                    activeLineIndex = 0
                },
                onDone = {
                    onReleaseAudio()
                    onBack()
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StepPill(
    stepNumber: Int,
    label: String,
    active: Boolean,
    done: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = when {
        active -> TalkieColors.IndigoPrimary
        done -> TalkieColors.EmeraldSoft
        else -> TalkieColors.Surface
    }
    val fg = when {
        active -> Color.White
        done -> TalkieColors.EmeraldSuccess
        else -> TalkieColors.TextSecondary
    }
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = if (active || done) null else BorderStroke(1.dp, TalkieColors.BorderLight)
    ) {
        Row(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (done) "✓ $label" else "$stepNumber. $label",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = fg
            )
        }
    }
}

@Composable
private fun Step1ConceptsView(
    concepts: List<LessonConcept>,
    helpLanguage: HelpLanguage,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Step 1 · Understand the Pattern",
                    style = MaterialTheme.typography.titleMedium,
                    color = TalkieColors.TextPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Learn the rule in ${helpLanguage.displayName} first so the conversation makes total sense.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TalkieColors.TextSecondary
                )
            }

            items(concepts) { concept ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = TalkieColors.Surface,
                    border = BorderStroke(1.dp, TalkieColors.BorderLight)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = concept.ruleTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = TalkieColors.IndigoDeep
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = TalkieColors.IndigoSoft
                        ) {
                            Text(
                                text = concept.pattern,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = TalkieColors.IndigoPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Text(
                            text = concept.explanationFor(helpLanguage),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TalkieColors.TextPrimary
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = TalkieColors.EmeraldSoft
                        ) {
                            Text(
                                text = "Say: \"${concept.exampleEn}\"",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = TalkieColors.EmeraldSuccess,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                        if (concept.avoidEn.isNotBlank()) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = TalkieColors.RoseSoft
                            ) {
                                Text(
                                    text = "Avoid: \"${concept.avoidEn}\"",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        textDecoration = TextDecoration.LineThrough
                                    ),
                                    color = TalkieColors.RoseError,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Surface(color = TalkieColors.Surface, shadowElevation = 4.dp) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Button(
                    onClick = onNext,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TalkieColors.IndigoPrimary)
                ) {
                    Text("Next: Hear Demo Chat", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun Step2DialogueView(
    lesson: GuidedLesson,
    helpLanguage: HelpLanguage,
    revealedCount: Int,
    activeLineIndex: Int,
    audioState: LessonAudioUiState,
    autoPlay: Boolean,
    onToggleAutoPlay: (Boolean) -> Unit,
    onTapLine: (Int) -> Unit,
    onNextLineOrFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleLines = lesson.dialogue.take(revealedCount)
    val listState = rememberLazyListState()

    LaunchedEffect(visibleLines.size) {
        if (visibleLines.isNotEmpty()) {
            listState.animateScrollToItem(visibleLines.lastIndex)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Voice pairing strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${lesson.maleName} (${lesson.maleVoice}) & ${lesson.femaleName} (${lesson.femaleVoice})",
                style = MaterialTheme.typography.labelSmall,
                color = TalkieColors.TextSecondary
            )

            FilterChip(
                selected = autoPlay,
                onClick = { onToggleAutoPlay(!autoPlay) },
                label = { Text(if (autoPlay) "Auto-Play On" else "Auto-Play") },
                leadingIcon = {
                    Icon(
                        imageVector = if (autoPlay) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
        }

        if (audioState.phase == LessonAudioPhase.ERROR && !audioState.errorMessage.isNullOrBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = TalkieColors.AmberSoft
            ) {
                Text(
                    text = audioState.errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TalkieColors.AmberWarn,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(visibleLines) { idx, line ->
                val isMale = line.speaker == "M"
                val speakerName = if (isMale) lesson.maleName else lesson.femaleName
                val voiceLabel = if (isMale) "Male · ${lesson.maleVoice}" else "Female · ${lesson.femaleVoice}"
                val isPlayingThis = audioState.activeLineIndex == idx &&
                    (audioState.phase == LessonAudioPhase.SPEAKING || audioState.phase == LessonAudioPhase.LOADING)

                DialogueLineCard(
                    line = line,
                    speakerName = speakerName,
                    voiceLabel = voiceLabel,
                    isMale = isMale,
                    isSelected = activeLineIndex == idx,
                    isLoading = isPlayingThis && audioState.phase == LessonAudioPhase.LOADING,
                    isSpeaking = isPlayingThis && audioState.phase == LessonAudioPhase.SPEAKING,
                    helpLanguage = helpLanguage,
                    onClick = { onTapLine(idx) }
                )
            }
        }

        Surface(color = TalkieColors.Surface, shadowElevation = 6.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { onTapLine(activeLineIndex) },
                    modifier = Modifier.height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Replay")
                    Spacer(Modifier.width(6.dp))
                    Text("Hear")
                }

                Button(
                    onClick = onNextLineOrFinish,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TalkieColors.IndigoPrimary)
                ) {
                    val hasMore = revealedCount < lesson.dialogue.size
                    Text(
                        text = if (hasMore) "Next Line (${revealedCount}/${lesson.dialogue.size})" else "Finish Lesson",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun DialogueLineCard(
    line: DialogueLine,
    speakerName: String,
    voiceLabel: String,
    isMale: Boolean,
    isSelected: Boolean,
    isLoading: Boolean,
    isSpeaking: Boolean,
    helpLanguage: HelpLanguage,
    onClick: () -> Unit
) {
    val accent = if (isMale) TalkieColors.IndigoPrimary else TalkieColors.CoralAccent
    val badgeBg = if (isMale) TalkieColors.IndigoSoft else TalkieColors.CoralSoft
    val badgeFg = if (isMale) TalkieColors.IndigoDeep else Color(0xFF9A3412)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = TalkieColors.Surface,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) accent else TalkieColors.BorderLight
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                    Text(
                        text = "$speakerName ($voiceLabel)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(badgeBg, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isLoading -> CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = accent
                        )
                        isSpeaking -> Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Speaking",
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        else -> Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Play line",
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = line.en,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = TalkieColors.TextPrimary
            )

            val translation = line.translationFor(helpLanguage)
            if (translation.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = translation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TalkieColors.TextSecondary
                )
            }

            val note = line.noteFor(helpLanguage)
            if (note.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = TalkieColors.Background
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = note,
                            style = MaterialTheme.typography.labelSmall,
                            color = TalkieColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Step3PracticeView(
    lesson: GuidedLesson,
    onPracticeLive: () -> Unit,
    onReplayLesson: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = TalkieColors.Surface,
            border = BorderStroke(1.dp, TalkieColors.BorderLight)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = TalkieColors.EmeraldSoft,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = TalkieColors.EmeraldSuccess,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                Text(
                    text = "Lesson Complete!",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TalkieColors.TextPrimary
                )
                Text(
                    text = "You learned '${lesson.title}' with step-by-step explanations. Ready to try speaking it live?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TalkieColors.TextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = onPracticeLive,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TalkieColors.IndigoPrimary)
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Now Practice This Live", style = MaterialTheme.typography.titleMedium, color = Color.White)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onReplayLesson,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.School, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Listen Again")
                    }
                    OutlinedButton(
                        onClick = onDone,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("All Lessons")
                    }
                }
            }
        }
    }
}
