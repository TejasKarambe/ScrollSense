package com.scrollsense.app.blocking

import javax.inject.Inject
import kotlin.random.Random

data class ArithmeticProblem(
    val left: Int,
    val right: Int,
    val operator: Char,
    val expectedAnswer: Int,
) {
    val prompt: String
        get() = "$left $operator $right = ?"
}

sealed interface UnlockTaskChallenge {
    data class SentenceChallenge(val sentence: String) : UnlockTaskChallenge
    data class ArithmeticChallenge(val problems: List<ArithmeticProblem>) : UnlockTaskChallenge
}

sealed interface TaskValidationResult {
    data object Success : TaskValidationResult
    data class Failure(val reason: String) : TaskValidationResult
}

class TaskUnlockManager @Inject constructor() {

    fun generateSentenceChallenge(index: Int? = null): UnlockTaskChallenge.SentenceChallenge {
        val chosenIndex = index?.let { it.mod(SENTENCES.size) } ?: Random.nextInt(SENTENCES.size)
        return UnlockTaskChallenge.SentenceChallenge(SENTENCES[chosenIndex])
    }

    fun generateArithmeticChallenge(random: Random = Random.Default): UnlockTaskChallenge.ArithmeticChallenge {
        val problems = List(ARITHMETIC_PROBLEM_COUNT) { idx ->
            when (idx % 3) {
                0 -> {
                    val a = random.nextInt(12, 48)
                    val b = random.nextInt(11, 39)
                    ArithmeticProblem(a, b, '+', a + b)
                }
                1 -> {
                    val a = random.nextInt(35, 89)
                    val b = random.nextInt(10, 34)
                    ArithmeticProblem(a, b, '-', a - b)
                }
                else -> {
                    val a = random.nextInt(3, 12)
                    val b = random.nextInt(3, 12)
                    ArithmeticProblem(a, b, '×', a * b)
                }
            }
        }
        return UnlockTaskChallenge.ArithmeticChallenge(problems)
    }

    fun validateSentence(
        challenge: UnlockTaskChallenge.SentenceChallenge,
        userInput: String,
    ): TaskValidationResult {
        val normalizedInput = userInput.trim()
        return if (normalizedInput == challenge.sentence) {
            TaskValidationResult.Success
        } else {
            TaskValidationResult.Failure("Sentence does not match exactly. Check capitalization and punctuation.")
        }
    }

    fun validateArithmetic(
        challenge: UnlockTaskChallenge.ArithmeticChallenge,
        userAnswers: List<String>,
    ): TaskValidationResult {
        if (userAnswers.size != challenge.problems.size) {
            return TaskValidationResult.Failure("Please answer all ${challenge.problems.size} problems.")
        }
        challenge.problems.forEachIndexed { index, problem ->
            val parsed = userAnswers[index].trim().toIntOrNull()
                ?: return TaskValidationResult.Failure("Problem ${index + 1} requires a valid number.")
            if (parsed != problem.expectedAnswer) {
                return TaskValidationResult.Failure("Problem ${index + 1} is incorrect. Try again.")
            }
        }
        return TaskValidationResult.Success
    }

    companion object {
        const val ARITHMETIC_PROBLEM_COUNT = 3

        val SENTENCES = listOf(
            "I choose intentional focus over endless scrolling.",
            "Five mindful minutes, then I will put my phone down.",
            "My attention is valuable and stays under my control.",
        )
    }
}
