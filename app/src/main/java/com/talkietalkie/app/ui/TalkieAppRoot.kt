package com.talkietalkie.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.talkietalkie.app.data.lessons.GuidedLesson
import com.talkietalkie.app.data.lessons.LessonItem
import com.talkietalkie.app.domain.CallPhase
import com.talkietalkie.app.ui.call.VoiceCallScreen
import com.talkietalkie.app.ui.components.SettingsDialog
import com.talkietalkie.app.ui.history.HistoryScreen
import com.talkietalkie.app.ui.home.TalkHomeScreen
import com.talkietalkie.app.ui.lessons.GuidedLessonFlowScreen
import com.talkietalkie.app.ui.scenarios.LessonsTabScreen
import com.talkietalkie.app.ui.scenarios.RoleplayTabScreen
import com.talkietalkie.app.ui.scorecard.ScorecardScreen
import com.talkietalkie.app.ui.splash.BrandedSplashScreen
import com.talkietalkie.app.ui.theme.TalkieColors

private enum class BottomTab(val label: String, val icon: ImageVector) {
    TALK("Talk", Icons.Rounded.Mic),
    LESSONS("Lessons", Icons.Rounded.AutoStories),
    ROLEPLAY("Roleplay", Icons.Rounded.TheaterComedy),
    HISTORY("History", Icons.Rounded.History)
}

private sealed interface PendingTalkAction {
    data class FreeTalk(val topic: String?) : PendingTalkAction
    data class Scenario(val item: LessonItem) : PendingTalkAction
}

@Composable
fun TalkieAppRoot(viewModel: TalkieViewModel) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsState()
    val callState by viewModel.callState.collectAsState()
    val voiceCoachState by viewModel.voiceCoachState.collectAsState()
    val lessonAudioState by viewModel.lessonAudioState.collectAsState()
    val historyAttempts by viewModel.completedAttempts.collectAsState()
    val unmasteredMistakes by viewModel.unmasteredMistakes.collectAsState()

    var showSplash by remember { mutableStateOf(true) }
    var currentTab by remember { mutableStateOf(BottomTab.TALK) }
    var showSettings by remember { mutableStateOf(false) }
    var activeScorecardId by remember { mutableStateOf<String?>(null) }
    var activeGuidedLesson by remember { mutableStateOf<GuidedLesson?>(null) }
    var autoPlayScorecardVoice by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<PendingTalkAction?>(null) }
    var showPermissionNotice by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingAction
        pendingAction = null
        if (granted && action != null) {
            when (action) {
                is PendingTalkAction.FreeTalk -> viewModel.startFreeTalk(action.topic)
                is PendingTalkAction.Scenario -> viewModel.startScenarioTalk(action.item)
            }
        } else if (!granted) {
            showPermissionNotice = true
        }
    }

    fun launchWithChecks(action: PendingTalkAction) {
        if (!prefs.hasApiKey) {
            showSettings = true
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            when (action) {
                is PendingTalkAction.FreeTalk -> viewModel.startFreeTalk(action.topic)
                is PendingTalkAction.Scenario -> viewModel.startScenarioTalk(action.item)
            }
        } else {
            pendingAction = action
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Automatically open scorecard (and auto-play voice coaching summary) when a call completes
    LaunchedEffect(callState.completedAttemptId) {
        val completedId = callState.completedAttemptId
        if (completedId != null) {
            autoPlayScorecardVoice = true
            activeScorecardId = completedId
            viewModel.resetCall()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val scorecardId = activeScorecardId
        val guidedLesson = activeGuidedLesson
        val isInCall = callState.phase != CallPhase.IDLE && callState.phase != CallPhase.FINISHED

        when {
            isInCall -> {
                VoiceCallScreen(
                    state = callState,
                    onToggleMute = viewModel::toggleMute,
                    onToggleTranscript = viewModel::toggleTranscript,
                    onEndCall = viewModel::endCall,
                    onRetry = viewModel::retryLastSession,
                    onOpenSettings = {
                        viewModel.resetCall()
                        showSettings = true
                    },
                    onDismissError = viewModel::resetCall
                )
            }

            guidedLesson != null -> {
                GuidedLessonFlowScreen(
                    lesson = guidedLesson,
                    helpLanguage = prefs.helpLanguage,
                    audioState = lessonAudioState,
                    onPlayLine = { idx, onDone ->
                        viewModel.speakGuidedLessonLine(guidedLesson, idx, onDone)
                    },
                    onStopAudio = viewModel::stopGuidedLessonAudio,
                    onReleaseAudio = viewModel::releaseGuidedLessonAudio,
                    onPracticeLive = { lesson ->
                        activeGuidedLesson = null
                        val related = lesson.relatedRoleplayId?.let { viewModel.findLessonById(it) }
                        if (related != null) {
                            launchWithChecks(PendingTalkAction.Scenario(related))
                        } else {
                            launchWithChecks(PendingTalkAction.FreeTalk("Practicing: ${lesson.title}"))
                        }
                    },
                    onBack = { activeGuidedLesson = null }
                )
            }

            scorecardId != null -> {
                val attempt by viewModel.observeAttempt(scorecardId).collectAsState(initial = null)
                ScorecardScreen(
                    attemptWithMistakes = attempt,
                    voiceCoachState = voiceCoachState,
                    autoPlayVoiceFeedback = autoPlayScorecardVoice,
                    helpLanguageLabel = prefs.helpLanguage.shortLabel,
                    onPlayVoiceFeedback = viewModel::playScorecardVoiceSummary,
                    onStopVoiceFeedback = viewModel::stopScorecardVoiceSummary,
                    onTryAgainNewStart = { data ->
                        activeScorecardId = null
                        autoPlayScorecardVoice = false
                        val item = viewModel.findLessonById(data.attempt.lessonId)
                        if (item != null) {
                            launchWithChecks(PendingTalkAction.Scenario(item))
                        } else {
                            launchWithChecks(PendingTalkAction.FreeTalk(null))
                        }
                    },
                    onBack = {
                        activeScorecardId = null
                        autoPlayScorecardVoice = false
                    },
                    onToggleMistakeMastered = viewModel::toggleMistakeMastered
                )
            }

            else -> {
                Scaffold(
                    containerColor = TalkieColors.Background,
                    bottomBar = {
                        NavigationBar(
                            containerColor = TalkieColors.Surface,
                            contentColor = TalkieColors.IndigoPrimary
                        ) {
                            BottomTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        if (tab == BottomTab.HISTORY && unmasteredMistakes.isNotEmpty()) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(
                                                        containerColor = TalkieColors.CoralAccent,
                                                        contentColor = Color.White
                                                    ) {
                                                        Text(unmasteredMistakes.size.coerceAtMost(99).toString())
                                                    }
                                                }
                                            ) {
                                                Icon(tab.icon, contentDescription = tab.label)
                                            }
                                        } else {
                                            Icon(tab.icon, contentDescription = tab.label)
                                        }
                                    },
                                    label = {
                                        val labelText = when (tab) {
                                            BottomTab.ROLEPLAY -> "Roleplay*"
                                            else -> tab.label
                                        }
                                        Text(labelText)
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = TalkieColors.IndigoPrimary,
                                        selectedTextColor = TalkieColors.IndigoDeep,
                                        indicatorColor = TalkieColors.IndigoSoft,
                                        unselectedIconColor = TalkieColors.TextSecondary,
                                        unselectedTextColor = TalkieColors.TextSecondary
                                    )
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    val contentModifier = Modifier.padding(innerPadding)
                    when (currentTab) {
                        BottomTab.TALK -> {
                            TalkHomeScreen(
                                preferences = prefs,
                                totalTalks = historyAttempts.size,
                                lastScore = historyAttempts.firstOrNull()?.attempt?.score,
                                onStartTalk = { topic ->
                                    launchWithChecks(PendingTalkAction.FreeTalk(topic))
                                },
                                onSelectHelpLanguage = viewModel::setHelpLanguage,
                                onOpenSettings = { showSettings = true },
                                modifier = contentModifier
                            )
                        }

                        BottomTab.LESSONS -> {
                            LessonsTabScreen(
                                guidedLessons = viewModel.guidedLessons,
                                helpLanguage = prefs.helpLanguage,
                                onOpenGuidedLesson = { lesson -> activeGuidedLesson = lesson },
                                modifier = contentModifier
                            )
                        }

                        BottomTab.ROLEPLAY -> {
                            RoleplayTabScreen(
                                roleplays = viewModel.roleplays,
                                helpLanguage = prefs.helpLanguage,
                                onStartDemoScenario = { item ->
                                    launchWithChecks(PendingTalkAction.Scenario(item))
                                },
                                modifier = contentModifier
                            )
                        }

                        BottomTab.HISTORY -> {
                            HistoryScreen(
                                attempts = historyAttempts,
                                unmasteredMistakes = unmasteredMistakes,
                                onOpenScorecard = { id ->
                                    autoPlayScorecardVoice = false
                                    activeScorecardId = id
                                },
                                onToggleMistakeMastered = viewModel::toggleMistakeMastered,
                                onDeleteAttempt = viewModel::deleteAttempt,
                                modifier = contentModifier
                            )
                        }
                    }
                }
            }
        }

        if (showSettings) {
            SettingsDialog(
                preferences = prefs,
                onDismiss = { showSettings = false },
                onSaveApiKey = viewModel::saveApiKey,
                onSelectLanguage = viewModel::setHelpLanguage,
                onSelectVoice = viewModel::setPreferredVoice,
                onSelectModel = viewModel::setModelPreference
            )
        }

        if (showPermissionNotice) {
            AlertDialog(
                onDismissRequest = { showPermissionNotice = false },
                title = { Text("Microphone Permission Needed") },
                text = {
                    Text("TalkieTalkie needs microphone access so you can speak live with your English tutor.")
                },
                confirmButton = {
                    TextButton(onClick = { showPermissionNotice = false }) {
                        Text("OK")
                    }
                }
            )
        }

        BrandedSplashScreen(
            visible = showSplash,
            onFinished = { showSplash = false }
        )
    }
}
