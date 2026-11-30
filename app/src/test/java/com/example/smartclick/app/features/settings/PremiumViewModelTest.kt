package com.example.smartclick.app.features.settings

import com.example.smartclick.app.domain.model.PricingPlan
import com.example.smartclick.app.domain.model.AuthState
import com.example.smartclick.app.domain.model.AuthUser
import com.example.smartclick.app.domain.repository.IAuthRepository
import com.example.smartclick.app.domain.repository.ISubscriptionRepository
import io.mockk.every
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.async
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PremiumViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: ISubscriptionRepository
    private lateinit var authRepository: IAuthRepository
    private lateinit var authState: MutableStateFlow<AuthState>
    private lateinit var viewModel: PremiumViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk(relaxed = true)
        coEvery { repository.billingMessages } returns MutableSharedFlow()
        authRepository = mockk(relaxed = true)
        authState = MutableStateFlow(AuthState.Guest)
        every { authRepository.isAvailable } returns true
        every { authRepository.authState } returns authState
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loadPlans when repository returns empty list sets error and isLoading false`() = runTest {
        coEvery { repository.availablePlans() } returns emptyList()

        viewModel = PremiumViewModel(repository, authRepository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.plans.isEmpty())
        assertFalse(state.isLoading)
        assertNotNull(state.error)
    }

    @Test
    fun `loadPlans when repository returns plans sets plans and clears error`() = runTest {
        val testPlans = listOf(
            PricingPlan("annual", "Annual", "$19.99", "per year", isBestValue = true)
        )
        coEvery { repository.availablePlans() } returns testPlans

        viewModel = PremiumViewModel(repository, authRepository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(testPlans, state.plans)
        assertFalse(state.isLoading)
        assertNull(state.error)
    }

    @Test
    fun `guest purchase emits one require login event and does not launch billing`() = runTest(testDispatcher) {
        coEvery { repository.availablePlans() } returns emptyList()
        viewModel = PremiumViewModel(repository, authRepository)
        val event = async(start = CoroutineStart.UNDISPATCHED) { viewModel.events.first() }

        val purchaseStarted = viewModel.onStartFreeTrial(Any(), "annual")

        assertFalse(purchaseStarted)
        assertEquals(PremiumEvent.RequireLogin("premium"), event.await())
        verify(exactly = 0) { repository.launchBillingFlow(any(), any()) }
    }

    @Test
    fun `signed in purchase proceeds without requiring login`() = runTest(testDispatcher) {
        coEvery { repository.availablePlans() } returns emptyList()
        authState.value = AuthState.SignedIn(AuthUser("uid", "a@b.com", "A", null, setOf("password")))
        viewModel = PremiumViewModel(repository, authRepository)

        assertTrue(viewModel.onStartFreeTrial(Any(), "annual"))
        verify(exactly = 1) { repository.launchBillingFlow(any(), "annual") }
    }

    @Test
    fun `unavailable authentication does not block purchase`() = runTest(testDispatcher) {
        coEvery { repository.availablePlans() } returns emptyList()
        every { authRepository.isAvailable } returns false
        viewModel = PremiumViewModel(repository, authRepository)

        assertTrue(viewModel.onStartFreeTrial(Any(), "annual"))
        verify(exactly = 1) { repository.launchBillingFlow(any(), "annual") }
    }

    @Test
    fun `purchase auth policy only requires login when auth is available and user is not signed in`() {
        assertTrue(shouldRequireLoginForPremiumPurchase(true, AuthState.Guest))
        assertFalse(shouldRequireLoginForPremiumPurchase(false, AuthState.Guest))
        assertFalse(
            shouldRequireLoginForPremiumPurchase(
                true,
                AuthState.SignedIn(AuthUser("uid", null, null, null, emptySet()))
            )
        )
    }
}
