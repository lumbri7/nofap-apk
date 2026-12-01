package com.momentum.app.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.momentum.app.core.common.Outcome
import com.momentum.app.di.AppContainer
import com.momentum.app.domain.model.UserProfile
import com.momentum.app.feature.app.AppViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OnboardingUiState(
    val step: Int = 0,
    val displayName: String = "",
    val busy: Boolean = false,
    val error: String? = null,
) {
    val totalSteps: Int
        get() = 2
}

class OnboardingViewModel(
    private val container: AppContainer,
    private val app: AppViewModel,
) : ViewModel() {

    private val _state = MutableStateFlow(
        OnboardingUiState(
            displayName = app.state.value.profile?.displayName
                ?.takeUnless { it.equals("Friend", ignoreCase = true) }
                .orEmpty(),
        )
    )
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()

    fun updateName(name: String) {
        _state.update { it.copy(displayName = name.take(50), error = null) }
    }

    fun next() {
        _state.update { it.copy(step = (it.step + 1).coerceAtMost(1)) }
    }

    fun back() {
        _state.update { it.copy(step = (it.step - 1).coerceAtLeast(0)) }
    }

    fun finish(onDone: () -> Unit) {
        val name = _state.value.displayName.trim()
        if (name.isEmpty()) {
            _state.update { it.copy(error = "Choose the name you’d like to see here.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            app.completeOnboarding(name) { result ->
                when (result) {
                    is Outcome.Success -> {
                        _state.update { it.copy(busy = false) }
                        onDone()
                    }

                    is Outcome.Failure -> _state.update {
                        it.copy(busy = false, error = result.error.message)
                    }
                }
            }
        }
    }

    val profile: UserProfile?
        get() = app.state.value.profile
}
