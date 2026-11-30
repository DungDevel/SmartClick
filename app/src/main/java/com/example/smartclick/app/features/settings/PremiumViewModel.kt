package com.example.smartclick.app.features.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartclick.app.domain.model.AuthState
import com.example.smartclick.app.domain.model.PricingPlan
import com.example.smartclick.app.domain.repository.IAuthRepository
import com.example.smartclick.app.domain.repository.ISubscriptionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** UI state cho màn hình Premium/Paywall. */
data class PremiumUiState(
    val plans: List<PricingPlan> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

sealed interface PremiumEvent {
    data class RequireLogin(val returnTo: String = "premium") : PremiumEvent
}

@HiltViewModel
class PremiumViewModel @Inject constructor(
    private val subscriptionRepository: ISubscriptionRepository,
    private val authRepository: IAuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PremiumUiState())
    val uiState: StateFlow<PremiumUiState> = _uiState.asStateFlow()

    val billingMessages: Flow<String> = subscriptionRepository.billingMessages
    val isPremium: Flow<Boolean> = subscriptionRepository.isPremium
    private val mutableEvents = MutableSharedFlow<PremiumEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<PremiumEvent> = mutableEvents.asSharedFlow()

    init {
        loadPlans()
    }

    private fun loadPlans() {
        viewModelScope.launch {
            _uiState.value = PremiumUiState(isLoading = true)
            try {
                val plans = subscriptionRepository.availablePlans()
                if (plans.isEmpty()) {
                    _uiState.value = PremiumUiState(isLoading = false, error = "Failed to load plans")
                } else {
                    _uiState.value = PremiumUiState(plans = plans, isLoading = false)
                }
            } catch (e: Exception) {
                _uiState.value = PremiumUiState(isLoading = false, error = e.message ?: "Failed to load plans")
            }
        }
    }

    fun onStartFreeTrial(activity: Any, planId: String = "premium_monthly"): Boolean {
        if (shouldRequireLoginForPremiumPurchase(authRepository.isAvailable, authRepository.authState.value)) {
            mutableEvents.tryEmit(PremiumEvent.RequireLogin())
            return false
        }
        subscriptionRepository.launchBillingFlow(activity, planId)
        return true
    }

    fun onRestorePurchase() {
        subscriptionRepository.restorePurchases()
    }

    fun retry() {
        loadPlans()
    }
}
