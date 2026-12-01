package com.momentum.app.feature.achievements

import androidx.lifecycle.ViewModel
import com.momentum.app.domain.model.AchievementCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AchievementsUiState(
    val filter: AchievementCategory? = null,
    val selectedAchievementId: String? = null,
)

class AchievementsViewModel : ViewModel() {

    private val _state = MutableStateFlow(AchievementsUiState())
    val state: StateFlow<AchievementsUiState> = _state.asStateFlow()

    fun setFilter(category: AchievementCategory?) {
        _state.update { it.copy(filter = category) }
    }

    fun selectAchievement(id: String?) {
        _state.update { it.copy(selectedAchievementId = id) }
    }
}
