package com.example.smartclick.app.features.auth

import com.example.smartclick.app.domain.model.AuthError
import com.example.smartclick.app.domain.model.AuthResult
import com.example.smartclick.app.domain.model.AuthState
import com.example.smartclick.app.domain.model.AuthUser
import com.example.smartclick.app.domain.repository.IAuthRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.resetMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: TestAuthRepository
    private lateinit var viewModel: AuthViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = TestAuthRepository()
        viewModel = AuthViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `successful email sign in requests navigation`() = runTest(dispatcher) {
        viewModel.setEmail("person@example.com")
        viewModel.setPassword("secret1")
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(1, repository.signInCalls)
        assertTrue(viewModel.uiState.value.shouldNavigateBack)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `failed email sign in exposes a localized resource and does not navigate`() = runTest(dispatcher) {
        repository.signInResult = AuthResult.Failure(AuthError.InvalidCredentials)
        viewModel.setEmail("person@example.com")
        viewModel.setPassword("secret1")
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(AuthError.InvalidCredentials.toMessageRes(), viewModel.uiState.value.errorMessageRes)
        assertFalse(viewModel.uiState.value.shouldNavigateBack)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `sign up calls repository and requests navigation on success`() = runTest(dispatcher) {
        viewModel.setMode(AuthFormMode.SignUp)
        viewModel.setEmail("person@example.com")
        viewModel.setPassword("secret1")
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(1, repository.signUpCalls)
        assertTrue(viewModel.uiState.value.shouldNavigateBack)
    }

    @Test
    fun `password reset reports success without navigating`() = runTest(dispatcher) {
        viewModel.setMode(AuthFormMode.ForgotPassword)
        viewModel.setEmail("person@example.com")
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(1, repository.resetCalls)
        assertNotNull(viewModel.uiState.value.successMessageRes)
        assertFalse(viewModel.uiState.value.shouldNavigateBack)
    }

    @Test
    fun `second submit is ignored while first request is loading`() = runTest(dispatcher) {
        val gate = CompletableDeferred<AuthResult<AuthUser>>()
        repository.signInGate = gate
        viewModel.setEmail("person@example.com")
        viewModel.setPassword("secret1")
        viewModel.submit()
        runCurrent()
        viewModel.submit()
        runCurrent()

        assertEquals(1, repository.signInCalls)
        assertTrue(viewModel.uiState.value.isLoading)
        gate.complete(AuthResult.Success(repository.testUser))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.shouldNavigateBack)
    }

    @Test
    fun `all domain auth errors have localized message resources`() {
        val errors = listOf(
            AuthError.InvalidCredentials, AuthError.EmailAlreadyInUse, AuthError.AccountConflict,
            AuthError.UserDisabled, AuthError.GoogleAccountUnavailable, AuthError.WeakPassword,
            AuthError.InvalidEmail, AuthError.UserNotFound,
            AuthError.TooManyRequests, AuthError.Network, AuthError.Cancelled,
            AuthError.RequiresRecentLogin, AuthError.Unknown
        )
        assertTrue(errors.all { it.toMessageRes() != 0 })
        assertNull(viewModel.uiState.value.errorMessageRes)
    }

    private class TestAuthRepository : IAuthRepository {
        override val isAvailable = true
        private val state = MutableStateFlow<AuthState>(AuthState.Guest)
        override val authState: StateFlow<AuthState> = state
        val testUser = AuthUser("test-uid", "person@example.com", "Person", null, setOf("password"))
        var signInResult: AuthResult<AuthUser> = AuthResult.Success(testUser)
        var signUpResult: AuthResult<AuthUser> = AuthResult.Success(testUser)
        var resetResult: AuthResult<Unit> = AuthResult.Success(Unit)
        var signInGate: CompletableDeferred<AuthResult<AuthUser>>? = null
        var signInCalls = 0
        var signUpCalls = 0
        var resetCalls = 0

        override suspend fun signInWithGoogleIdToken(idToken: String): AuthResult<AuthUser> = AuthResult.Success(testUser)
        override suspend fun signUpEmail(email: String, password: String): AuthResult<AuthUser> {
            signUpCalls++
            return signUpResult
        }
        override suspend fun signInEmail(email: String, password: String): AuthResult<AuthUser> {
            signInCalls++
            return signInGate?.await() ?: signInResult
        }
        override suspend fun sendPasswordReset(email: String): AuthResult<Unit> {
            resetCalls++
            return resetResult
        }
        override suspend fun signOut(): AuthResult<Unit> = AuthResult.Success(Unit)
        override suspend fun deleteAccount(): AuthResult<Unit> = AuthResult.Success(Unit)
    }
}
