package com.momentum.app.feature.relapse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.momentum.app.core.common.Outcome
import com.momentum.app.di.AppContainer
import com.momentum.app.domain.model.RelapseEvent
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

data class RelapseUiState(
    val useNow: Boolean = true,
    val customDate: LocalDate = LocalDate.now(),
    val customTime: LocalTime = LocalTime.now().withSecond(0).withNano(0),
    val note: String = "",
    val busy: Boolean = false,
    val error: String? = null,
    val fieldError: String? = null,
)

class RelapseViewModel(
    private val container: AppContainer,
    private val app: AppViewModel,
) : ViewModel() {

    private val _state = MutableStateFlow(RelapseUiState())
    val state: StateFlow<RelapseUiState> = _state.asStateFlow()

    val zone: ZoneId = ZoneId.systemDefault()

    fun setUseNow(useNow: Boolean) {
        _state.update { it.copy(useNow = useNow, fieldError = null, error = null) }
    }

    fun setDate(date: LocalDate) {
        _state.update { it.copy(customDate = date) }
    }

    fun setTime(time: LocalTime) {
        _state.update { it.copy(customTime = time.withSecond(0).withNano(0)) }
    }

    fun updateNote(note: String) {
        _state.update { it.copy(note = note.take(StreakTimeValidator.MAX_NOTE_LENGTH)) }
    }

    fun submit(attempt: StreakAttempt, now: Instant, onRecorded: (RelapseEvent) -> Unit) {
        val occurredAt = if (_state.value.useNow) {
            now
        } else {
            _state.value.customDate.atTime(_state.value.customTime).atZone(zone).toInstant()
        }
        val note = _state.value.note.trim().takeIf { it.isNotEmpty() }
        when (val validation = StreakTimeValidator.validateRelapse(attempt.startedAt, occurredAt, now, note)) {
            is StreakTimeValidation.Invalid -> {
                _state.update { it.copy(fieldError = validation.message) }
                return
            }

            StreakTimeValidation.Valid -> Unit
        }

        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null, fieldError = null) }
            app.recordRelapse(attempt.id, occurredAt, note) { result ->
                when (result) {
                    is Outcome.Success -> {
                        _state.update { it.copy(busy = false) }
                        onRecorded(result.value)
                    }

                    is Outcome.Failure -> _state.update {
                        it.copy(busy = false, error = result.error.message)
                    }
                }
            }
        }
    }
}
