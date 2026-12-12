package com.talkietalkie.app

import android.app.Application
import com.talkietalkie.app.data.db.TalkDatabase
import com.talkietalkie.app.data.lessons.LessonRepository
import com.talkietalkie.app.data.prefs.UserPreferencesRepository
import com.talkietalkie.app.domain.LessonAudioPlayer
import com.talkietalkie.app.domain.ScorecardVoiceCoach
import com.talkietalkie.app.domain.SessionController

class TalkieTalkieApp : Application() {

    val database: TalkDatabase by lazy { TalkDatabase.getInstance(this) }
    val lessonRepository: LessonRepository by lazy { LessonRepository(this) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(this) }

    val sessionController: SessionController by lazy {
        SessionController(
            talkDao = database.talkDao(),
            prefsRepo = preferencesRepository
        )
    }

    val scorecardVoiceCoach: ScorecardVoiceCoach by lazy {
        ScorecardVoiceCoach()
    }

    val lessonAudioPlayer: LessonAudioPlayer by lazy {
        LessonAudioPlayer()
    }
}
