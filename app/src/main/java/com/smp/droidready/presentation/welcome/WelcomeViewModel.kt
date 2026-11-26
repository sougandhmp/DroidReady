package com.smp.droidready.presentation.welcome

import javax.inject.Inject
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.viewModelScope
import com.smp.droidready.domain.usecase.CompleteOnboardingUseCase
import com.smp.droidready.presentation.mvi.MviViewModel
import kotlinx.coroutines.launch

data object WelcomeState

sealed interface WelcomeIntent {
    data object Start : WelcomeIntent
}

sealed interface WelcomeEffect {
    data object OpenHome : WelcomeEffect
}

@HiltViewModel
class WelcomeViewModel @Inject constructor(private val completeOnboarding: CompleteOnboardingUseCase) :
    MviViewModel<WelcomeState, WelcomeIntent, WelcomeEffect>(WelcomeState) {

    override fun onIntent(intent: WelcomeIntent) {
        when (intent) {
            WelcomeIntent.Start -> viewModelScope.launch {
                completeOnboarding()
                send(WelcomeEffect.OpenHome)
            }
        }
    }
}
