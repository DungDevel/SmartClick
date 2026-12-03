package com.example.smartclick.app.features.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartclick.R
import com.example.smartclick.app.domain.model.AuthError
import com.example.smartclick.app.domain.model.AuthResult
import com.example.smartclick.app.domain.model.AuthState
import com.example.smartclick.app.domain.repository.IAuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthUiState(
    val mode: AuthFormMode = AuthFormMode.SignIn,
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val errorMessageRes: Int? = null,
    val successMessageRes: Int? = null,
    val shouldNavigateBack: Boolean = false,
    val authState: AuthState = AuthState.Guest
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: IAuthRepository
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = mutableUiState.asStateFlow()
    private var googleRequestPending = false

    init {
        viewModelScope.launch {
            authRepository.authState.collect { authState ->
                mutableUiState.value = mutableUiState.value.copy(authState = authState)
            }
        }
    }

    val isAvailable: Boolean get() = authRepository.isAvailable
    val currentAuthState: AuthState get() = authRepository.authState.value

    fun setMode(mode: AuthFormMode) {
        if (mutableUiState.value.isLoading) return
        mutableUiState.value = mutableUiState.value.copy(
            mode = mode,
            password = if (mode == AuthFormMode.ForgotPassword) "" else mutableUiState.value.password,
            errorMessageRes = null,
            successMessageRes = null
        )
    }

    fun setEmail(email: String) {
        mutableUiState.value = mutableUiState.value.copy(email = email, errorMessageRes = null, successMessageRes = null)
    }

    fun setPassword(password: String) {
        mutableUiState.value = mutableUiState.value.copy(password = password, errorMessageRes = null)
    }

    fun submit() {
        val state = mutableUiState.value
        if (state.isLoading) return
        val validationError = validateAuthInput(state.mode, state.email, state.password)
        if (validationError != null) {
            mutableUiState.value = state.copy(
                errorMessageRes = when (validationError) {
                    AuthInputError.InvalidEmail -> R.string.auth_invalid_email
                    AuthInputError.PasswordTooShort -> R.string.auth_password_too_short
                },
                successMessageRes = null
            )
            return
        }

        mutableUiState.value = state.copy(isLoading = true, errorMessageRes = null, successMessageRes = null)
        viewModelScope.launch {
            try {
                when (state.mode) {
                    AuthFormMode.SignIn -> completeAuth(authRepository.signInEmail(state.email.trim(), state.password))
                    AuthFormMode.SignUp -> completeAuth(authRepository.signUpEmail(state.email.trim(), state.password))
                    AuthFormMode.ForgotPassword -> completePasswordReset(authRepository.sendPasswordReset(state.email.trim()))
                }
            } catch (cancellation: CancellationException) {
                mutableUiState.value = mutableUiState.value.copy(isLoading = false)
                throw cancellation
            } catch (_: Exception) {
                showError(AuthError.Unknown)
            }
        }
    }

    fun beginGoogleSignIn(): Boolean {
        if (mutableUiState.value.isLoading) return false
        googleRequestPending = true
        mutableUiState.value = mutableUiState.value.copy(isLoading = true, errorMessageRes = null, successMessageRes = null)
        return true
    }

    fun signInWithGoogleIdToken(idToken: String) {
        if (!googleRequestPending) return
        googleRequestPending = false
        if (idToken.isBlank()) {
            showError(AuthError.InvalidCredentials)
            return
        }
        viewModelScope.launch {
            try {
                completeAuth(authRepository.signInWithGoogleIdToken(idToken))
            } catch (cancellation: CancellationException) {
                mutableUiState.value = mutableUiState.value.copy(isLoading = false)
                throw cancellation
            } catch (_: Exception) {
                showError(AuthError.Unknown)
            }
        }
    }

    fun googleSignInFailed(error: AuthError) {
        googleRequestPending = false
        mutableUiState.value = mutableUiState.value.copy(
            isLoading = false,
            errorMessageRes = if (error == AuthError.Cancelled) null else error.toMessageRes(),
            successMessageRes = null
        )
    }

    fun signOut() = runAccountAction(authRepository::signOut)

    fun deleteAccount() = runAccountAction(authRepository::deleteAccount, R.string.auth_account_deleted)

    fun onNavigationHandled() {
        mutableUiState.value = mutableUiState.value.copy(shouldNavigateBack = false)
    }

    private fun runAccountAction(action: suspend () -> AuthResult<Unit>, successMessageRes: Int? = null) {
        if (mutableUiState.value.isLoading) return
        mutableUiState.value = mutableUiState.value.copy(isLoading = true, errorMessageRes = null, successMessageRes = null)
        viewModelScope.launch {
            try {
                when (val result = action()) {
                    is AuthResult.Success -> mutableUiState.value = mutableUiState.value.copy(
                        isLoading = false,
                        successMessageRes = successMessageRes
                    )
                    is AuthResult.Failure -> showError(result.error)
                }
            } catch (cancellation: CancellationException) {
                mutableUiState.value = mutableUiState.value.copy(isLoading = false)
                throw cancellation
            } catch (_: Exception) {
                showError(AuthError.Unknown)
            }
        }
    }

    private fun completeAuth(result: AuthResult<*>) {
        when (result) {
            is AuthResult.Success -> mutableUiState.value = mutableUiState.value.copy(
                isLoading = false,
                shouldNavigateBack = true,
                errorMessageRes = null,
                successMessageRes = null
            )
            is AuthResult.Failure -> showError(result.error)
        }
    }

    private fun completePasswordReset(result: AuthResult<Unit>) {
        when (result) {
            is AuthResult.Success -> mutableUiState.value = mutableUiState.value.copy(
                isLoading = false,
                errorMessageRes = null,
                successMessageRes = R.string.auth_password_reset_sent
            )
            is AuthResult.Failure -> showError(result.error)
        }
    }

    private fun showError(error: AuthError) {
        mutableUiState.value = mutableUiState.value.copy(
            isLoading = false,
            errorMessageRes = if (error == AuthError.Cancelled) null else error.toMessageRes(),
            successMessageRes = null
        )
    }
}
