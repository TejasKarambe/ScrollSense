package com.scrollsense.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.scrollsense.app.core.permission.PermissionManager
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.repository.PreferencesRepository
import com.scrollsense.app.presentation.navigation.ScrollSenseApp
import com.scrollsense.app.presentation.theme.ScrollSenseTheme
import com.scrollsense.app.tracking.inspector.InspectorFeatureEntry
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class MainUiState(
    val isLoading: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

@HiltViewModel
class MainViewModel @Inject constructor(
    preferencesRepository: PreferencesRepository,
    private val permissionManager: PermissionManager,
) : ViewModel() {

    val uiState: StateFlow<MainUiState> = preferencesRepository.preferences
        .map { prefs ->
            MainUiState(
                isLoading = false,
                onboardingCompleted = prefs.onboardingCompleted,
                themeMode = prefs.themeMode,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = MainUiState(),
        )

    fun refreshPermissionStatus() {
        permissionManager.refreshPermissionStatus()
    }
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()

    @Inject
    lateinit var inspectorFeatureEntry: InspectorFeatureEntry

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
            ScrollSenseTheme(themeMode = uiState.themeMode) {
                ScrollSenseApp(
                    isLoading = uiState.isLoading,
                    onboardingCompleted = uiState.onboardingCompleted,
                    inspectorFeatureEntry = inspectorFeatureEntry,
                    onResumeRefresh = mainViewModel::refreshPermissionStatus,
                )
            }
        }
    }
}
