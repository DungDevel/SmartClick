package com.example.smartclick.app.data.noop

import com.example.smartclick.app.domain.model.*
import com.example.smartclick.app.domain.repository.IAuthRepository
import com.example.smartclick.app.domain.repository.ISubscriptionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

class NoOpAuthRepository @Inject constructor() : IAuthRepository {
    override val isAvailable: Boolean = false
    override val authState = kotlinx.coroutines.flow.MutableStateFlow<AuthState>(AuthState.Guest)
    override suspend fun signInWithGoogleIdToken(idToken: String): AuthResult<AuthUser> = unavailable()
    override suspend fun signUpEmail(email: String, password: String): AuthResult<AuthUser> = unavailable()
    override suspend fun signInEmail(email: String, password: String): AuthResult<AuthUser> = unavailable()
    override suspend fun sendPasswordReset(email: String): AuthResult<Unit> = unavailable()
    override suspend fun signOut(): AuthResult<Unit> = AuthResult.Success(Unit)
    override suspend fun deleteAccount(): AuthResult<Unit> = unavailable()

    private fun <T> unavailable(): AuthResult<T> = AuthResult.Failure(AuthError.Unknown)
}
class NoOpSubscriptionRepository : ISubscriptionRepository {
    override val isPremium: Flow<Boolean> = flowOf(false)
    override val currentPlan: Flow<SubscriptionPlan> = flowOf(SubscriptionPlan.FREE)
    override val billingMessages: Flow<String> = kotlinx.coroutines.flow.emptyFlow()
    override suspend fun availablePlans(): List<PricingPlan> = emptyList()
    override suspend fun subscribe(plan: SubscriptionPlan) {}
    override fun launchBillingFlow(activity: Any, planId: String) {}
    override fun restorePurchases() {}
}

