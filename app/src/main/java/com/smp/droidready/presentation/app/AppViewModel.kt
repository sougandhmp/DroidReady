package com.smp.droidready.presentation.app

import javax.inject.Inject
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.viewModelScope
import com.smp.droidready.domain.model.Settings
import com.smp.droidready.domain.usecase.ApplySchedulesUseCase
import com.smp.droidready.domain.usecase.ObserveSettingsUseCase
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.presentation.mvi.MviViewModel
import kotlinx.coroutines.launch

/** [settings] is null until read, which keeps the splash screen up. */
data class AppState(val settings: Settings? = null)

sealed interface AppIntent {
    data object Sync : AppIntent
}

/** App-wide state: the theme, the start screen and the sync made at launch. */
@HiltViewModel
class AppViewModel @Inject constructor(
    observeSettings: ObserveSettingsUseCase,
    private val syncContent: SyncContentUseCase,
    applySchedules: ApplySchedulesUseCase,
) : MviViewModel<AppState, AppIntent, Nothing>(AppState()) {

    init {
        viewModelScope.launch {
            observeSettings().collect { reduce { copy(settings = it) } }
        }
        viewModelScope.launch { applySchedules() }
        onIntent(AppIntent.Sync)
    }

    override fun onIntent(intent: AppIntent) {
        when (intent) {
            AppIntent.Sync -> viewModelScope.launch { syncContent(requested = false) }
        }
    }
}
