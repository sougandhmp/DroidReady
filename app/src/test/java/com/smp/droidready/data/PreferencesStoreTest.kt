package com.smp.droidready.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.smp.droidready.case
import com.smp.droidready.data.preferences.PreferencesStore
import com.smp.droidready.data.repository.SettingsRepositoryImpl
import com.smp.droidready.domain.model.Settings
import com.smp.droidready.domain.model.SpeechAccent
import com.smp.droidready.domain.model.SpeechPitch
import com.smp.droidready.domain.model.SpeechSettings
import com.smp.droidready.domain.model.SpeechSpeed
import com.smp.droidready.domain.model.StudyProgress
import com.smp.droidready.domain.model.TextSize
import com.smp.droidready.domain.model.ThemeMode
import com.smp.droidready.domain.repository.SettingsRepository
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource

class PreferencesStoreTest {
    @TempDir
    lateinit var folder: File

    /** A real preferences file, so that what is saved is what is read back. */
    private fun TestScope.dataStore(): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder, "test.preferences_pb")
        }

    class Change(val save: suspend SettingsRepository.() -> Unit, val expected: Settings)

    /** Through the repository, which checks that it passes each change to the right place. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("settingChanges")
    fun aChangedSettingIsReadBack(change: Change) = runTest {
        val repository = SettingsRepositoryImpl(PreferencesStore(dataStore()))
        change.save(repository)
        assertEquals(change.expected, repository.settings.first())
    }

    @ParameterizedTest(name = "unknown value for {0}")
    @ValueSource(strings = ["theme", "text_size", "speech_speed", "speech_pitch", "speech_accent"])
    fun anUnknownSavedValueFallsBackToTheDefault(key: String) = runTest {
        val data = dataStore()
        data.edit { it[stringPreferencesKey(key)] = "SomethingElse" }
        assertEquals(Settings(), PreferencesStore(data).settings.first())
    }

    @Test
    fun aNewInstallHasTheDefaults() = runTest {
        val store = PreferencesStore(dataStore())
        assertEquals(Settings(), store.settings.first())
        assertEquals(StudyProgress(), store.totals.first())
        assertNull(store.contentVersion())
        assertNull(store.lastSyncedTime().first())
    }

    @Test
    fun theInterviewDateCanBeRemovedAndSyncDetailsAreSaved() = runTest {
        val store = PreferencesStore(dataStore())
        store.setInterviewDay(5)
        store.setInterviewDay(null)
        store.setContentVersion(13)
        store.setLastSynced(5_000)
        assertNull(store.settings.first().interviewDay)
        assertEquals(13, store.contentVersion())
        assertEquals(5_000L, store.lastSyncedTime().first())
    }

    @Test
    fun ticksCanBeUndoneAndEachTopicKeepsItsLatestPosition() = runTest {
        val store = PreferencesStore(dataStore())
        store.setLastTopic("kotlin")
        listOf("kotlin" to true, "compose" to true, "kotlin" to false)
            .forEach { (id, done) -> store.setTopicDone(id, done) }
        listOf("kotlin:one" to true, "kotlin:two" to true, "kotlin:one" to false)
            .forEach { (key, checked) -> store.setItemChecked(key, checked) }
        listOf("kotlin" to 3, "compose" to 1, "kotlin" to 9)
            .forEach { (id, block) -> store.setReadingPosition(id, block) }

        val totals = store.totals.first()
        assertEquals("kotlin", totals.lastTopic)
        assertEquals(setOf("compose"), totals.doneTopics)
        assertEquals(setOf("kotlin:two"), totals.checkedItems)
        assertEquals(mapOf("compose" to 1, "kotlin" to 9), totals.readingPositions)
    }

    @Test
    fun activityCountsEachItemOnceADayAndForgetsDetailAfterAWeek() = runTest {
        val store = PreferencesStore(dataStore())
        store.recordActivity(93, "old")
        store.recordActivity(94, "kept")
        store.recordActivity(100, "k1")
        store.recordActivity(100, "k1")
        store.recordActivity(100, "k2")

        val totals = store.totals.first()
        assertEquals(mapOf(94L to 1, 100L to 2), totals.recentActivity)
        // The day still counts towards a streak after its detail is gone.
        assertEquals(setOf(93L, 94L, 100L), totals.studyDays)
    }

    @Test
    fun quizAnswersAddToTheTotals() = runTest {
        val store = PreferencesStore(dataStore())
        store.recordQuizAnswer("q1", correct = true, today = 100)
        store.recordQuizAnswer("q2", correct = false, today = 100)

        val totals = store.totals.first()
        assertEquals(2 to 1, totals.quizAnswered to totals.quizCorrect)
        assertEquals(mapOf(100L to 2), totals.recentActivity)
    }

    @Test
    fun damagedEntriesAreSkipped() = runTest {
        val data = dataStore()
        data.edit {
            it[stringSetPreferencesKey("study_days")] = setOf("100", "soon")
            it[stringSetPreferencesKey("recent_activity")] = setOf("100:k1", "broken")
            it[stringSetPreferencesKey("reading_positions")] = setOf("a=b=4", "c=many")
        }
        val totals = PreferencesStore(data).totals.first()
        assertEquals(setOf(100L), totals.studyDays)
        assertEquals(mapOf(100L to 1), totals.recentActivity)
        assertEquals(mapOf("a=b" to 4), totals.readingPositions)
    }

    @Test
    fun legacyQuestionStateIsReadThenCleared() = runTest {
        val data = dataStore()
        data.edit {
            it[stringSetPreferencesKey("learned")] = setOf("a")
            it[stringSetPreferencesKey("learning")] = setOf("b")
            it[stringSetPreferencesKey("bookmarks")] = setOf("c")
        }
        val store = PreferencesStore(data)
        val old = store.legacyQuestionState()
        assertEquals(listOf(setOf("a"), setOf("b"), setOf("c")), listOf(old.mastered, old.learning, old.bookmarks))

        store.clearLegacyQuestionState()
        assertTrue(store.legacyQuestionState().isEmpty)
    }

    @Test
    fun anUnreadableFileShowsTheDefaults() = runTest {
        val store = PreferencesStore(BrokenDataStore(readFailure = IOException("unreadable")))
        assertEquals(Settings(), store.settings.first())
        assertNull(store.contentVersion())
    }

    @Test
    fun otherReadErrorsAreNotHidden() {
        val store = PreferencesStore(BrokenDataStore(readFailure = IllegalStateException("bug")))
        assertThrows<IllegalStateException> { runTest { store.settings.first() } }
    }

    @Test
    fun aFailedSaveIsIgnoredForUserActionsButReportedToSync() {
        val store = PreferencesStore(BrokenDataStore(writeFailure = IOException("full")))
        runTest {
            store.setName("Sam")
            store.recordQuizAnswer("q1", correct = true, today = 1)
        }
        // Sync must know, or it would believe the version was recorded.
        assertThrows<IOException> { runTest { store.setContentVersion(2) } }
    }

    companion object {
        private fun change(name: String, expected: Settings, save: suspend SettingsRepository.() -> Unit) =
            case(name, Change(save, expected))

        private val speech = SpeechSettings(
            SpeechSpeed.Faster, SpeechPitch.Higher, SpeechAccent.Indian, announceCode = false,
        )

        @JvmStatic
        fun settingChanges() = listOf(
            change("name", Settings(name = "Sam")) { setName("Sam") },
            change("target role", Settings(targetRole = "Lead")) { setTargetRole("Lead") },
            change("interview date", Settings(interviewDay = 42)) { setInterviewDay(42) },
            change("daily reminder", Settings(dailyReminder = true)) { setDailyReminder(true) },
            change("Wi-Fi only", Settings(wifiOnly = true)) { setWifiOnly(true) },
            change("theme", Settings(themeMode = ThemeMode.Dark)) { setThemeMode(ThemeMode.Dark) },
            change("text size", Settings(textSize = TextSize.Small)) { setTextSize(TextSize.Small) },
            change("show all details", Settings(showAllDetails = true)) { setShowAllDetails(true) },
            change("voice", Settings(speech = speech)) { setSpeech(speech) },
            change("onboarding", Settings(onboarded = true)) { setOnboarded() },
        )
    }
}
