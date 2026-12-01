package com.momentum.app.feature.journey

import androidx.lifecycle.ViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class JourneyUiState(
    val month: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate? = null,
)

class JourneyViewModel : ViewModel() {

    private val _state = MutableStateFlow(JourneyUiState())
    val state: StateFlow<JourneyUiState> = _state.asStateFlow()

    val zone: ZoneId = ZoneId.systemDefault()

    fun previousMonth() {
        _state.update { it.copy(month = it.month.minusMonths(1), selectedDate = null) }
    }

    fun nextMonth(currentMonth: YearMonth = YearMonth.now(zone)) {
        _state.update {
            if (it.month.isBefore(currentMonth)) {
                it.copy(month = it.month.plusMonths(1), selectedDate = null)
            } else {
                it
            }
        }
    }

    fun selectDate(date: LocalDate?) {
        _state.update { it.copy(selectedDate = if (it.selectedDate == date) null else date) }
    }

    fun showToday() {
        val today = LocalDate.now(zone)
        _state.update { it.copy(month = YearMonth.from(today), selectedDate = today) }
    }

    fun canGoForward(): Boolean = _state.value.month.isBefore(YearMonth.now(zone))
}
