package com.talkietalkie.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScoreCalculatorTest {

    @Test
    fun `zero learner turns yields null score`() {
        val result = ScoreCalculator.calculate(
            learnerTurns = 0,
            goalCompleted = false,
            phrasesUsedCount = 0,
            totalTargetPhrases = 3,
            grammarMistakeTurns = 0
        )
        assertNull(result.totalScore)
    }

    @Test
    fun `scenario scoring matches 30-30-40 rubric`() {
        // goal met (30) + 1/3 phrases (10) + 2/5 clean turns (16) = 56
        val result = ScoreCalculator.calculate(
            learnerTurns = 5,
            goalCompleted = true,
            phrasesUsedCount = 1,
            totalTargetPhrases = 3,
            grammarMistakeTurns = 3
        )
        assertEquals(56, result.totalScore)
        assertEquals(30, result.goalPoints)
        assertEquals(10, result.phrasePoints)
        assertEquals(16, result.grammarPoints)
    }

    @Test
    fun `free talk scoring scales depth up to 10 turns and weights grammar at 70`() {
        // 12 turns (>=10 -> 30 depth) + 10/12 clean turns (58 grammar) = 88
        val longTalk = ScoreCalculator.calculate(
            learnerTurns = 12,
            goalCompleted = true,
            phrasesUsedCount = 0,
            totalTargetPhrases = 0,
            grammarMistakeTurns = 2
        )
        assertEquals(30, longTalk.goalPoints)
        assertEquals(58, longTalk.grammarPoints)
        assertEquals(88, longTalk.totalScore)

        // 5 turns (15 depth) + 5/5 clean turns (70 grammar) = 85
        val shortCleanTalk = ScoreCalculator.calculate(
            learnerTurns = 5,
            goalCompleted = false,
            phrasesUsedCount = 0,
            totalTargetPhrases = 0,
            grammarMistakeTurns = 0
        )
        assertEquals(15, shortCleanTalk.goalPoints)
        assertEquals(70, shortCleanTalk.grammarPoints)
        assertEquals(85, shortCleanTalk.totalScore)
    }
}
