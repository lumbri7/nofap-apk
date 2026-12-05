package com.momentum.app.feature.achievements

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AchievementsUiState(
    val selectedMilestoneId: String? = null,
)

class AchievementsViewModel : ViewModel() {

    private val _state = MutableStateFlow(AchievementsUiState())
    val state: StateFlow<AchievementsUiState> = _state.asStateFlow()

    fun selectMilestone(id: String?) {
        _state.update { it.copy(selectedMilestoneId = id) }
    }
}
