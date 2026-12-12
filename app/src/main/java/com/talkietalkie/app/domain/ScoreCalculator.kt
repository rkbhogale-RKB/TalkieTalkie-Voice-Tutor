package com.talkietalkie.app.domain

import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Deterministic lesson/talk score calculator.
 * The Gemini 4 Live model supplies facts (`goalCompleted`, `phrasesUsed`, `mistakes`);
 * the app computes the numeric score locally for consistency.
 */
object ScoreCalculator {

    data class ScoreBreakdown(
        val totalScore: Int?,
        val goalPoints: Int,
        val phrasePoints: Int,
        val grammarPoints: Int
    )

    fun calculate(
        learnerTurns: Int,
        goalCompleted: Boolean?,
        phrasesUsedCount: Int,
        totalTargetPhrases: Int,
        grammarMistakeTurns: Int
    ): ScoreBreakdown {
        if (learnerTurns <= 0) {
            return ScoreBreakdown(
                totalScore = null,
                goalPoints = 0,
                phrasePoints = 0,
                grammarPoints = 0
            )
        }

        val cleanTurns = (learnerTurns - grammarMistakeTurns).coerceIn(0, learnerTurns)

        return if (totalTargetPhrases > 0) {
            // Scenario / Lesson / Roleplay rubric: 30 (goal) + 30 (phrases) + 40 (grammar)
            val goalPts = if (goalCompleted == true) 30 else 0
            val clampedPhrases = phrasesUsedCount.coerceIn(0, totalTargetPhrases)
            val phrasePts = ((clampedPhrases.toFloat() / totalTargetPhrases) * 30f).roundToInt()
            val grammarPts = ((cleanTurns.toFloat() / learnerTurns) * 40f).roundToInt()
            ScoreBreakdown(
                totalScore = (goalPts + phrasePts + grammarPts).coerceIn(0, 100),
                goalPoints = goalPts,
                phrasePoints = phrasePts,
                grammarPoints = grammarPts
            )
        } else {
            // Free Talk rubric (10+ turns): 30 (conversation depth) + 70 (grammar & clarity)
            val depthPts = ((min(learnerTurns, 10) / 10f) * 30f).roundToInt()
            val grammarPts = ((cleanTurns.toFloat() / learnerTurns) * 70f).roundToInt()
            ScoreBreakdown(
                totalScore = (depthPts + grammarPts).coerceIn(0, 100),
                goalPoints = depthPts,
                phrasePoints = 0,
                grammarPoints = grammarPts
            )
        }
    }
}
