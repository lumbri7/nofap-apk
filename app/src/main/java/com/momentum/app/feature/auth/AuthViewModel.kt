package com.momentum.app.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.momentum.app.core.common.Outcome
import com.momentum.app.di.AppContainer
import com.momentum.app.domain.repository.SignUpResult
import com.momentum.app.domain.usecase.FieldValidation
import com.momentum.app.domain.usecase.InputValidation
import com.momentum.app.feature.app.AppViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val busy: Boolean = false,
    val error: String? = null,
    val info: String? = null,
    val validation: FieldValidation = FieldValidation(),
    val confirmationSentTo: String? = null,
)

class AuthViewModel(
    private val container: AppContainer,
    private val app: AppViewModel,
) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    val isCloudConfigured: Boolean
        get() = container.isCloudConfigured

    fun signIn(email: String, password: String, onSuccess: () -> Unit) {
        val validation = InputValidation.login(email, password)
        _state.update { it.copy(validation = validation, error = null, info = null) }
        if (validation.hasErrors) return

        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            when (val result = container.authRepository.signIn(email.trim(), password)) {
                is Outcome.Success -> {
                    app.onAuthenticated()
                    _state.update { it.copy(busy = false) }
                    onSuccess()
                }

                is Outcome.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.message)
                }
            }
        }
    }

    fun signUp(
        email: String,
        password: String,
        confirmation: String,
        onSuccess: () -> Unit,
    ) {
        val validation = InputValidation.signUp(email, password, confirmation)
        _state.update { it.copy(validation = validation, error = null, info = null) }
        if (validation.hasErrors) return

        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            when (val result = container.authRepository.signUp(email.trim(), password)) {
                is Outcome.Success -> {
                    val value: SignUpResult = result.value
                    if (value.user != null) {
                        app.onAuthenticated()
                        _state.update { it.copy(busy = false) }
                        onSuccess()
                    } else {
                        _state.update {
                            it.copy(
                                busy = false,
                                confirmationSentTo = email.trim(),
                                info = "We sent a confirmation link to ${email.trim()}. Open it on this device, then come back and sign in.",
                            )
                        }
                    }
                }

                is Outcome.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.message)
                }
            }
        }
    }

    fun sendPasswordReset(email: String) {
        val emailError = InputValidation.email(email)
        _state.update {
            it.copy(validation = FieldValidation(emailError = emailError), error = null, info = null)
        }
        if (emailError != null) return

        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            when (val result = container.authRepository.sendPasswordReset(email.trim())) {
                is Outcome.Success -> _state.update {
                    it.copy(
                        busy = false,
                        info = "If that email has an account, a reset link is on its way. The link returns you to MOMENTUM.",
                    )
                }

                is Outcome.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.message)
                }
            }
        }
    }

    fun updatePassword(password: String, confirmation: String, onSuccess: () -> Unit) {
        val passwordError = InputValidation.password(password)
        val confirmError = InputValidation.confirmPassword(password, confirmation)
        _state.update {
            it.copy(
                validation = FieldValidation(passwordError = passwordError, confirmPasswordError = confirmError),
                error = null,
                info = null,
            )
        }
        if (passwordError != null || confirmError != null) return

        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            when (val result = container.authRepository.updatePassword(password)) {
                is Outcome.Success -> {
                    _state.update { it.copy(busy = false) }
                    app.clearPasswordRecovery()
                    onSuccess()
                }

                is Outcome.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.message)
                }
            }
        }
    }

    fun clearMessages() {
        _state.update { it.copy(error = null, info = null, validation = FieldValidation()) }
    }
}
