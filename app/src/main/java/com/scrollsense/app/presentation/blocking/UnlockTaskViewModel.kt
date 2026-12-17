package com.scrollsense.app.presentation.blocking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrollsense.app.blocking.BlockingManager
import com.scrollsense.app.blocking.TaskUnlockManager
import com.scrollsense.app.blocking.TaskValidationResult
import com.scrollsense.app.blocking.UnlockOutcome
import com.scrollsense.app.blocking.UnlockTaskChallenge
import com.scrollsense.app.blocking.model.UnlockMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class UnlockTaskUiState(
    val isLoading: Boolean = true,
    val challenge: UnlockTaskChallenge? = null,
    val sentenceInput: String = "",
    val arithmeticAnswers: List<String> = List(TaskUnlockManager.ARITHMETIC_PROBLEM_COUNT) { "" },
    val errorMessage: String? = null,
    val isCooldownActive: Boolean = false,
    val cooldownRemainingMillis: Long = 0L,
    val isStrictModeActive: Boolean = false,
    val strictRemainingMillis: Long = 0L,
    val unlockSucceeded: Boolean = false,
)

@HiltViewModel
class UnlockTaskViewModel @Inject constructor(
    private val blockingManager: BlockingManager,
    private val taskUnlockManager: TaskUnlockManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(UnlockTaskUiState())
    val uiState: StateFlow<UnlockTaskUiState> = _uiState.asStateFlow()

    private var currentMode: UnlockMode = UnlockMode.TASK_ARITHMETIC

    init {
        viewModelScope.launch {
            val initialEvaluation = blockingManager.evaluationState.first()
            currentMode = initialEvaluation.config.unlockMode
            val initialChallenge = createChallengeForMode(currentMode)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    challenge = initialChallenge,
                    isCooldownActive = initialEvaluation.isCooldownActive,
                    cooldownRemainingMillis = initialEvaluation.cooldownRemainingMillis,
                    isStrictModeActive = initialEvaluation.isStrictModeActive,
                    strictRemainingMillis = initialEvaluation.strictRemainingMillis,
                )
            }

            blockingManager.evaluationState.collect { eval ->
                _uiState.update { state ->
                    state.copy(
                        isCooldownActive = eval.isCooldownActive,
                        cooldownRemainingMillis = eval.cooldownRemainingMillis,
                        isStrictModeActive = eval.isStrictModeActive,
                        strictRemainingMillis = eval.strictRemainingMillis,
                    )
                }
            }
        }
    }

    fun onSentenceInputChanged(input: String) {
        _uiState.update {
            it.copy(sentenceInput = input, errorMessage = null)
        }
    }

    fun onArithmeticAnswerChanged(index: Int, answer: String) {
        _uiState.update { state ->
            val updated = state.arithmeticAnswers.toMutableList()
            if (index in updated.indices) {
                updated[index] = answer
            }
            state.copy(arithmeticAnswers = updated, errorMessage = null)
        }
    }

    fun regenerateChallenge() {
        val nextChallenge = createChallengeForMode(currentMode)
        _uiState.update {
            it.copy(
                challenge = nextChallenge,
                sentenceInput = "",
                arithmeticAnswers = List(TaskUnlockManager.ARITHMETIC_PROBLEM_COUNT) { "" },
                errorMessage = null,
            )
        }
    }

    fun submitSolution() {
        val state = _uiState.value
        val challenge = state.challenge ?: return

        val validation = when (challenge) {
            is UnlockTaskChallenge.SentenceChallenge ->
                taskUnlockManager.validateSentence(challenge, state.sentenceInput)
            is UnlockTaskChallenge.ArithmeticChallenge ->
                taskUnlockManager.validateArithmetic(challenge, state.arithmeticAnswers)
        }

        when (validation) {
            is TaskValidationResult.Failure -> {
                _uiState.update { it.copy(errorMessage = validation.reason) }
            }
            TaskValidationResult.Success -> {
                viewModelScope.launch {
                    when (val outcome = blockingManager.grantTemporaryUnlock5Min()) {
                        UnlockOutcome.Granted -> {
                            _uiState.update {
                                it.copy(errorMessage = null, unlockSucceeded = true)
                            }
                        }
                        is UnlockOutcome.Denied -> {
                            _uiState.update {
                                it.copy(errorMessage = outcome.reason)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun createChallengeForMode(mode: UnlockMode): UnlockTaskChallenge {
        return when (mode) {
            UnlockMode.TASK_SENTENCE -> taskUnlockManager.generateSentenceChallenge()
            UnlockMode.TASK_ARITHMETIC,
            UnlockMode.MANUAL -> taskUnlockManager.generateArithmeticChallenge()
        }
    }
}
