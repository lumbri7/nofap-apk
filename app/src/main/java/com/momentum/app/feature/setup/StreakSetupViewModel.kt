package com.momentum.app.feature.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.momentum.app.core.common.Outcome
import com.momentum.app.di.AppContainer
import com.momentum.app.domain.model.StreakAttempt
import com.momentum.app.domain.usecase.StreakTimeValidation
import com.momentum.app.domain.usecase.StreakTimeValidator
import com.momentum.app.feature.app.AppViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StreakSetupUiState(
    val useNow: Boolean = true,
    val customDate: LocalDate = LocalDate.now(),
    val customTime: LocalTime = LocalTime.now().withSecond(0).withNano(0),
    val busy: Boolean = false,
    val error: String? = null,
    val fieldError: String? = null,
)

class StreakSetupViewModel(
    private val container: AppContainer,
    private val app: AppViewModel,
) : ViewModel() {

    private val _state = MutableStateFlow(StreakSetupUiState())
    val state: StateFlow<StreakSetupUiState> = _state.asStateFlow()

    val zone: ZoneId = ZoneId.systemDefault()

    fun setUseNow(useNow: Boolean) {
        _state.update { it.copy(useNow = useNow, fieldError = null, error = null) }
    }

    fun setDate(date: LocalDate) {
        _state.update { it.copy(customDate = date, fieldError = null, error = null) }
    }

    fun setTime(time: LocalTime) {
        _state.update { it.copy(customTime = time.withSecond(0).withNano(0), fieldError = null, error = null) }
    }

    fun resolveInstant(now: Instant): Instant = if (_state.value.useNow) {
        now
    } else {
        _state.value.customDate.atTime(_state.value.customTime).atZone(zone).toInstant()
    }

    fun start(now: Instant, onStarted: (StreakAttempt) -> Unit) {
        val startedAt = resolveInstant(now)
        when (val validation = StreakTimeValidator.validateStart(startedAt, now)) {
            is StreakTimeValidation.Invalid -> {
                _state.update { it.copy(fieldError = validation.message, error = null) }
                return
            }

            StreakTimeValidation.Valid -> Unit
        }
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null, fieldError = null) }
            app.startStreak(startedAt, zone) { result ->
                when (result) {
                    is Outcome.Success -> {
                        _state.update { it.copy(busy = false) }
                        onStarted(result.value)
                    }

                    is Outcome.Failure -> _state.update {
                        it.copy(busy = false, error = result.error.message)
                    }
                }
            }
        }
    }
}
