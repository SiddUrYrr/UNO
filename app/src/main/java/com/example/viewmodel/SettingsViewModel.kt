package com.example.viewmodel

import androidx.lifecycle.ViewModel
import com.example.model.AppSettings
import com.example.model.TableThemeOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class SettingsViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(AppSettings())
    val uiState: StateFlow<AppSettings> = _uiState.asStateFlow()

    fun updateDisplayName(name: String) {
        _uiState.update { it.copy(displayName = name.take(16)) }
    }

    fun selectAvatar(index: Int) {
        _uiState.update { it.copy(selectedAvatarIndex = index.coerceIn(0, 7)) }
    }

    fun toggleSoundEffects() {
        _uiState.update { it.copy(soundEffects = !it.soundEffects) }
    }

    fun toggleAmbientMusic() {
        _uiState.update { it.copy(ambientMusic = !it.ambientMusic) }
    }

    fun toggleHaptics() {
        _uiState.update { it.copy(hapticFeedback = !it.hapticFeedback) }
    }

    fun updateMasterVolume(volume: Float) {
        _uiState.update { it.copy(masterVolume = volume.coerceIn(0f, 1f)) }
    }

    fun toggleAutoSort() {
        _uiState.update { it.copy(autoSortHand = !it.autoSortHand) }
    }

    fun toggleHighlightPlayable() {
        _uiState.update { it.copy(highlightPlayable = !it.highlightPlayable) }
    }

    fun toggleFannedHand() {
        _uiState.update { it.copy(fannedHandLayout = !it.fannedHandLayout) }
    }

    fun selectTableTheme(option: TableThemeOption) {
        _uiState.update { it.copy(tableTheme = option) }
    }
}
