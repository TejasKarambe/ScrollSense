package com.scrollsense.app.blocking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TaskUnlockManagerTest {

    private val manager = TaskUnlockManager()

    @Test
    fun `sentence validation succeeds on exact trimmed match and fails otherwise`() {
        val challenge = manager.generateSentenceChallenge(index = 0)

        val success = manager.validateSentence(challenge, "  ${challenge.sentence}  ")
        assertTrue(success is TaskValidationResult.Success)

        val wrongCase = manager.validateSentence(challenge, challenge.sentence.lowercase())
        assertTrue(wrongCase is TaskValidationResult.Failure)

        val empty = manager.validateSentence(challenge, "")
        assertTrue(empty is TaskValidationResult.Failure)
    }

    @Test
    fun `arithmetic validation generates 3 problems and enforces exact answers`() {
        val challenge = manager.generateArithmeticChallenge(Random(42))
        assertEquals(TaskUnlockManager.ARITHMETIC_PROBLEM_COUNT, challenge.problems.size)

        val correctAnswers = challenge.problems.map { it.expectedAnswer.toString() }
        val success = manager.validateArithmetic(challenge, correctAnswers)
        assertTrue(success is TaskValidationResult.Success)

        val wrongAnswers = correctAnswers.toMutableList().apply {
            this[1] = (challenge.problems[1].expectedAnswer + 1).toString()
        }
        assertTrue(manager.validateArithmetic(challenge, wrongAnswers) is TaskValidationResult.Failure)

        val nonNumeric = correctAnswers.toMutableList().apply { this[0] = "abc" }
        assertTrue(manager.validateArithmetic(challenge, nonNumeric) is TaskValidationResult.Failure)

        val missing = correctAnswers.dropLast(1)
        assertTrue(manager.validateArithmetic(challenge, missing) is TaskValidationResult.Failure)
    }
}
