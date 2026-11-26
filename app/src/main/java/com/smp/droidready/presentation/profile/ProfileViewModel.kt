package com.smp.droidready.presentation.profile

import com.smp.droidready.domain.usecase.UpdateTextSizeUseCase
import com.smp.droidready.domain.usecase.SetShowAllDetailsUseCase
import com.smp.droidready.domain.model.TextSize
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.smp.droidready.domain.model.ThemeMode
import com.smp.droidready.domain.usecase.GetContentVersionUseCase
import com.smp.droidready.domain.usecase.ObserveLastSyncedUseCase
import com.smp.droidready.domain.usecase.ObserveSettingsUseCase
import com.smp.droidready.domain.usecase.ObserveSyncStatusUseCase
import com.smp.droidready.domain.usecase.SaveProfileUseCase
import com.smp.droidready.domain.usecase.SetDailyReminderUseCase
import com.smp.droidready.domain.usecase.SetInterviewDayUseCase
import com.smp.droidready.domain.usecase.SetWifiOnlyUseCase
import com.smp.droidready.domain.usecase.StudyDays
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.domain.usecase.Today
import com.smp.droidready.domain.usecase.UpdateThemeUseCase
import com.smp.droidready.presentation.ContentStatus
import com.smp.droidready.presentation.mvi.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

enum class ProfileDialog { EditProfile, InterviewDate, About }

data class ProfileState(
    val loaded: Boolean = false,
    val name: String = "",
    val targetRole: String = "",
    val interviewDay: Long? = null,
    val today: Long = 0,
    val dailyReminder: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.System,
    val wifiOnly: Boolean = false,
    val showAllDetails: Boolean = false,
    val textSize: TextSize = TextSize.Default,
    /** The day content was last confirmed current, or null if never. */
    val lastSyncedDay: Long? = null,
    val contentVersion: Int? = null,
    val status: ContentStatus = ContentStatus(loaded = true),
    val dialog: ProfileDialog? = null,
) {
    /** Days until the interview: 0 is today, negative is past, null is not set. */
    val daysToInterview: Long? get() = interviewDay?.let { it - today }
}

sealed interface ProfileIntent {
    data class DialogRequested(val dialog: ProfileDialog) : ProfileIntent
    data object DialogDismissed : ProfileIntent
    data class ProfileSaved(val name: String, val targetRole: String) : ProfileIntent
    data class InterviewDayChosen(val day: Long?) : ProfileIntent
    data class ReminderChanged(val enabled: Boolean) : ProfileIntent
    data class DarkThemeChanged(val dark: Boolean) : ProfileIntent
    data class WifiOnlyChanged(val enabled: Boolean) : ProfileIntent
    data class ShowAllDetailsChanged(val enabled: Boolean) : ProfileIntent
    data class TextSizeChanged(val size: TextSize) : ProfileIntent
    data object CheckForUpdates : ProfileIntent
    data object FeedbackClicked : ProfileIntent
}

sealed interface ProfileEffect {
    data object OpenFeedback : ProfileEffect
}

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    observeSettings: ObserveSettingsUseCase,
    observeSyncStatus: ObserveSyncStatusUseCase,
    observeLastSynced: ObserveLastSyncedUseCase,
    private val contentVersion: GetContentVersionUseCase,
    private val saveProfile: SaveProfileUseCase,
    private val setInterviewDay: SetInterviewDayUseCase,
    private val setDailyReminder: SetDailyReminderUseCase,
    private val updateTheme: UpdateThemeUseCase,
    private val setWifiOnly: SetWifiOnlyUseCase,
    private val setShowAllDetails: SetShowAllDetailsUseCase,
    private val updateTextSize: UpdateTextSizeUseCase,
    private val syncContent: SyncContentUseCase,
    today: Today,
) : MviViewModel<ProfileState, ProfileIntent, ProfileEffect>(
    ProfileState(
        today = today(),
        dialog = savedState.get<String>(DIALOG)?.let(ProfileDialog::valueOf),
    )
) {
    init {
        viewModelScope.launch {
            observeSettings().collect {
                reduce {
                    copy(
                        loaded = true,
                        name = it.name,
                        targetRole = it.targetRole,
                        interviewDay = it.interviewDay,
                        dailyReminder = it.dailyReminder,
                        themeMode = it.themeMode,
                        wifiOnly = it.wifiOnly,
                        showAllDetails = it.showAllDetails,
                        textSize = it.textSize,
                    )
                }
            }
        }
        viewModelScope.launch {
            observeSyncStatus().collect { reduce { copy(status = status.with(it)) } }
        }
        viewModelScope.launch {
            observeLastSynced().collect { time ->
                val version = contentVersion()
                reduce {
                    copy(
                        lastSyncedDay = time?.let { StudyDays.today(it) },
                        contentVersion = version,
                    )
                }
            }
        }
    }

    override fun onIntent(intent: ProfileIntent) {
        when (intent) {
            is ProfileIntent.DialogRequested -> show(intent.dialog)
            ProfileIntent.DialogDismissed -> show(null)
            is ProfileIntent.ProfileSaved -> {
                show(null)
                viewModelScope.launch { saveProfile(intent.name, intent.targetRole) }
            }
            is ProfileIntent.InterviewDayChosen -> {
                show(null)
                viewModelScope.launch { setInterviewDay(intent.day) }
            }
            is ProfileIntent.ReminderChanged ->
                viewModelScope.launch { setDailyReminder(intent.enabled) }
            is ProfileIntent.DarkThemeChanged -> viewModelScope.launch {
                updateTheme(if (intent.dark) ThemeMode.Dark else ThemeMode.Light)
            }
            is ProfileIntent.WifiOnlyChanged ->
                viewModelScope.launch { setWifiOnly(intent.enabled) }
            is ProfileIntent.ShowAllDetailsChanged ->
                viewModelScope.launch { setShowAllDetails(intent.enabled) }
            is ProfileIntent.TextSizeChanged ->
                viewModelScope.launch { updateTextSize(intent.size) }
            ProfileIntent.CheckForUpdates ->
                viewModelScope.launch { syncContent(requested = true) }
            ProfileIntent.FeedbackClicked -> send(ProfileEffect.OpenFeedback)
        }
    }

    private fun show(dialog: ProfileDialog?) {
        savedState[DIALOG] = dialog?.name
        reduce { copy(dialog = dialog) }
    }

    private companion object {
        const val DIALOG = "dialog"
    }
}
