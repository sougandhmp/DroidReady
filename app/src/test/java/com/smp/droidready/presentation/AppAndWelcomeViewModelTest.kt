package com.smp.droidready.presentation

import com.smp.droidready.FakeContentRepository
import com.smp.droidready.FakeDevice
import com.smp.droidready.FakeSettingsRepository
import com.smp.droidready.MainDispatcherExtension
import com.smp.droidready.domain.usecase.ApplySchedulesUseCase
import com.smp.droidready.domain.usecase.CompleteOnboardingUseCase
import com.smp.droidready.domain.usecase.ObserveSettingsUseCase
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.presentation.app.AppIntent
import com.smp.droidready.presentation.app.AppViewModel
import com.smp.droidready.presentation.welcome.WelcomeEffect
import com.smp.droidready.presentation.welcome.WelcomeIntent
import com.smp.droidready.presentation.welcome.WelcomeViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.api.Test

class AppAndWelcomeViewModelTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val content = FakeContentRepository()
    private val settings = FakeSettingsRepository()
    private val device = FakeDevice()

    private fun app() = AppViewModel(
        ObserveSettingsUseCase(settings),
        SyncContentUseCase(content, settings, device, device),
        ApplySchedulesUseCase(settings, device, device),
    )

    @Test
    fun launchReadsSettingsSchedulesWorkAndSyncs() = runTest {
        settings.setDailyReminder(true)
        settings.setWifiOnly(true)

        val viewModel = app()

        assertEquals(settings.settings.value, viewModel.state.value.settings)
        assertTrue(device.reminderOn)
        assertEquals(true, device.syncOnWifiOnly)
        assertEquals(1, content.syncCount)
    }

    @Test
    fun theStateFollowsSettingsAndAnotherSyncCanBeAsked() = runTest {
        val viewModel = app()

        settings.setName("Sam")
        viewModel.onIntent(AppIntent.Sync)

        assertEquals("Sam", viewModel.state.value.settings?.name)
        assertEquals(2, content.syncCount)
    }

    @Test
    fun startingSavesOnboardingThenOpensHome() = runTest {
        val viewModel = WelcomeViewModel(CompleteOnboardingUseCase(settings))

        viewModel.onIntent(WelcomeIntent.Start)

        assertTrue(settings.settings.value.onboarded)
        assertEquals(WelcomeEffect.OpenHome, viewModel.effects.first())
    }
}
