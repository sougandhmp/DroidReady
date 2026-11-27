package com.smp.droidready.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.smp.droidready.data.local.QuestionStateEntity
import com.smp.droidready.data.preferences.PreferencesStore
import com.smp.droidready.data.repository.StudyRepositoryImpl
import com.smp.droidready.data.repository.TimeSource
import com.smp.droidready.domain.model.Rating
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class StudyRepositoryImplTest {
    @TempDir
    lateinit var folder: File

    private val states = FakeQuestionStateDao()
    private var now = 1_000L

    private fun TestScope.dataStore(): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder, "study.preferences_pb")
        }

    private fun repository(preferences: PreferencesStore) =
        StudyRepositoryImpl(states, preferences, TimeSource { now })

    private suspend fun DataStore<Preferences>.saveLegacyState() {
        edit {
            it[stringSetPreferencesKey("learned")] = setOf("mastered", "both")
            it[stringSetPreferencesKey("learning")] = setOf("learning")
            it[stringSetPreferencesKey("bookmarks")] = setOf("saved", "both")
        }
    }

    @Test
    fun progressSortsQuestionsIntoMasteredLearningAndBookmarked() = runTest {
        val repository = repository(PreferencesStore(dataStore()))
        repository.rateQuestion("known", mastered = true, today = 1)
        repository.rateQuestion("unsure", mastered = false, today = 1)
        repository.setBookmarked("saved", true)

        val progress = repository.progress.first()
        assertEquals(setOf("known"), progress.mastered)
        // A bookmark alone doesn't make a question one being learned.
        assertEquals(setOf("unsure"), progress.learning)
        assertEquals(setOf("saved"), progress.bookmarks)
    }

    @Test
    fun ratingReturnsTheOldRatingAndCountsTheDay() = runTest {
        val repository = repository(PreferencesStore(dataStore()))
        assertEquals(Rating(), repository.rateQuestion("k1", mastered = false, today = 7))
        now = 2_000
        assertEquals(Rating(false, 1_000), repository.rateQuestion("k1", mastered = true, today = 7))
        assertEquals(setOf(7L), repository.progress.first().studyDays)
    }

    @Test
    fun undoPutsTheOldRatingBackAndKeepsTheBookmark() = runTest {
        val repository = repository(PreferencesStore(dataStore()))
        repository.setBookmarked("k1", true)
        val before = repository.rateQuestion("k1", mastered = true, today = 7)

        repository.restoreRating("k1", before)

        assertEquals(QuestionStateEntity("k1", isBookmarked = true), states.rows.value["k1"])
    }

    @Test
    fun removingABookmarkKeepsTheRating() = runTest {
        val repository = repository(PreferencesStore(dataStore()))
        repository.rateQuestion("k1", mastered = true, today = 7)
        repository.setBookmarked("k1", true)
        repository.setBookmarked("k1", false)

        val progress = repository.progress.first()
        assertEquals(setOf("k1"), progress.mastered)
        assertTrue(progress.bookmarks.isEmpty())
    }

    @Test
    fun totalsAndTicksAreSavedInPreferences() = runTest {
        val repository = repository(PreferencesStore(dataStore()))
        repository.recordQuizAnswer("q1", correct = true, today = 3)
        repository.setTopicDone("kotlin", true)
        repository.setItemChecked("kotlin:one", true)
        repository.setLastTopic("kotlin")
        repository.setReadingPosition("kotlin", 4)

        val progress = repository.progress.first()
        assertEquals(1, progress.quizCorrect)
        assertEquals(setOf("kotlin"), progress.doneTopics)
        assertEquals(setOf("kotlin:one"), progress.checkedItems)
        assertEquals("kotlin", progress.lastTopic)
        assertEquals(mapOf("kotlin" to 4), progress.readingPositions)
    }

    @Test
    fun oldProgressMovesIntoTheDatabaseOnceAndIsThenRemoved() = runTest {
        val data = dataStore()
        data.saveLegacyState()
        val preferences = PreferencesStore(data)
        val repository = repository(preferences)

        val progress = repository.progress.first()

        assertEquals(setOf("mastered", "both"), progress.mastered)
        assertEquals(setOf("learning"), progress.learning)
        assertEquals(setOf("saved", "both"), progress.bookmarks)
        // The old format had no time, and a bookmark alone was never reviewed.
        assertEquals(0L, states.rows.value.getValue("mastered").lastReviewed)
        assertEquals(null, states.rows.value.getValue("saved").lastReviewed)
        assertTrue(preferences.legacyQuestionState().isEmpty)

        // Anything written to the old keys later is not moved a second time.
        data.edit { it[stringSetPreferencesKey("bookmarks")] = setOf("late") }
        repository.setBookmarked("another", true)
        assertTrue("late" !in states.rows.value)
    }

    @Test
    fun oldProgressNeverOverwritesWhatTheDatabaseHas() = runTest {
        val data = dataStore()
        data.saveLegacyState()
        val newer = QuestionStateEntity("mastered", isMastered = false, lastReviewed = 500)
        states.rows.value = mapOf("mastered" to newer)

        repository(PreferencesStore(data)).progress.first()

        assertEquals(newer, states.rows.value["mastered"])
    }

    @Test
    fun oldProgressIsKeptAndTriedAgainIfTheDatabaseCannotSaveIt() = runTest {
        val data = dataStore()
        data.saveLegacyState()
        val preferences = PreferencesStore(data)
        val repository = repository(preferences)
        states.insertFailure = IOException("disk full")

        val failure = runCatching { repository.setBookmarked("k1", true) }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals(setOf("saved", "both"), preferences.legacyQuestionState().bookmarks)

        repository.setBookmarked("k1", true)
        assertEquals(setOf("k1", "saved", "both"), repository.progress.first().bookmarks)
        assertTrue(preferences.legacyQuestionState().isEmpty)
    }
}
