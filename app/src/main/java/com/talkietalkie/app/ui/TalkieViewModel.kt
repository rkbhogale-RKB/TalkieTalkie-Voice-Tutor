package com.talkietalkie.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.talkietalkie.app.TalkieTalkieApp
import com.talkietalkie.app.data.db.AttemptWithMistakes
import com.talkietalkie.app.data.db.MistakeEntity
import com.talkietalkie.app.data.lessons.FreeTalkFactory
import com.talkietalkie.app.data.lessons.GuidedLesson
import com.talkietalkie.app.data.lessons.LessonItem
import com.talkietalkie.app.data.prefs.UserPreferences
import com.talkietalkie.app.domain.CallUiState
import com.talkietalkie.app.domain.LessonAudioUiState
import com.talkietalkie.app.domain.VoiceCoachUiState
import com.talkietalkie.app.live.HelpLanguage
import com.talkietalkie.app.live.LiveModelPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TalkieViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as TalkieTalkieApp
    private val dao = app.database.talkDao()
    private val prefsRepo = app.preferencesRepository
    private val lessonRepo = app.lessonRepository
    private val sessionController = app.sessionController
    private val voiceCoach = app.scorecardVoiceCoach
    private val lessonAudioPlayer = app.lessonAudioPlayer

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPreferences()
    )

    val callState: StateFlow<CallUiState> = sessionController.uiState
    val voiceCoachState: StateFlow<VoiceCoachUiState> = voiceCoach.uiState
    val lessonAudioState: StateFlow<LessonAudioUiState> = lessonAudioPlayer.uiState

    val completedAttempts: StateFlow<List<AttemptWithMistakes>> =
        dao.observeCompletedAttempts().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val unmasteredMistakes: StateFlow<List<MistakeEntity>> =
        dao.observeUnmasteredMistakes().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val lessons: List<LessonItem> = lessonRepo.getLessons()
    val guidedLessons: List<GuidedLesson> = lessonRepo.loadGuidedLessons()
    val roleplays: List<LessonItem> = lessonRepo.getRoleplays()

    fun observeAttempt(attemptId: String): Flow<AttemptWithMistakes?> =
        dao.observeAttempt(attemptId)

    fun startFreeTalk(topicPrompt: String? = null) {
        val prefs = preferences.value
        val apiKey = prefs.effectiveApiKey
        if (apiKey.isBlank()) return

        val config = FreeTalkFactory.createConfig(
            helpLanguage = prefs.helpLanguage,
            topicPrompt = topicPrompt,
            voiceName = prefs.preferredVoice,
            modelPreference = prefs.modelPreference
        )
        sessionController.startSession(
            apiKey = apiKey,
            config = config,
            lessonId = FreeTalkFactory.FREE_TALK_LESSON_ID,
            mode = "free_talk"
        )
    }

    fun startScenarioTalk(item: LessonItem) {
        val prefs = preferences.value
        val apiKey = prefs.effectiveApiKey
        if (apiKey.isBlank()) return

        val config = item.toSessionConfig(
            helpLanguage = prefs.helpLanguage,
            modelPreference = prefs.modelPreference
        )
        sessionController.startSession(
            apiKey = apiKey,
            config = config,
            lessonId = item.id,
            mode = item.section
        )
    }

    fun retryLastSession() = sessionController.retryLastSession()

    fun toggleMute() = sessionController.toggleMute()

    fun toggleTranscript() = sessionController.toggleTranscript()

    fun endCall() = sessionController.endCall()

    fun resetCall() = sessionController.resetState()

    fun setHelpLanguage(language: HelpLanguage) {
        viewModelScope.launch { prefsRepo.setHelpLanguage(language) }
    }

    fun saveApiKey(key: String) {
        viewModelScope.launch { prefsRepo.setCustomApiKey(key) }
    }

    fun setPreferredVoice(voice: String) {
        viewModelScope.launch { prefsRepo.setPreferredVoice(voice) }
    }

    fun setModelPreference(preference: LiveModelPreference) {
        viewModelScope.launch { prefsRepo.setModelPreference(preference) }
    }

    fun toggleMistakeMastered(mistakeId: Long, mastered: Boolean) {
        viewModelScope.launch { dao.setMistakeMastered(mistakeId, mastered) }
    }

    fun deleteAttempt(attemptId: String) {
        viewModelScope.launch { dao.deleteAttempt(attemptId) }
    }

    fun playScorecardVoiceSummary(attemptWithMistakes: AttemptWithMistakes) {
        val prefs = preferences.value
        if (!prefs.hasApiKey) return
        voiceCoach.playSummary(
            apiKey = prefs.effectiveApiKey,
            attemptWithMistakes = attemptWithMistakes,
            helpLanguage = prefs.helpLanguage,
            voiceName = prefs.preferredVoice,
            modelPreference = prefs.modelPreference
        )
    }

    fun stopScorecardVoiceSummary() {
        voiceCoach.stop()
    }

    fun findLessonById(lessonId: String): LessonItem? = lessonRepo.findById(lessonId)

    fun speakGuidedLessonLine(
        lesson: GuidedLesson,
        lineIndex: Int,
        onFinished: (() -> Unit)? = null
    ) {
        val line = lesson.dialogue.getOrNull(lineIndex) ?: return
        val prefs = preferences.value
        lessonAudioPlayer.speakLine(
            apiKey = prefs.effectiveApiKey,
            lesson = lesson,
            lineIndex = lineIndex,
            speaker = line.speaker,
            text = line.en,
            modelPreference = prefs.modelPreference,
            onFinished = onFinished
        )
    }

    fun stopGuidedLessonAudio() = lessonAudioPlayer.stopPlayback()

    fun releaseGuidedLessonAudio() = lessonAudioPlayer.release()
}
