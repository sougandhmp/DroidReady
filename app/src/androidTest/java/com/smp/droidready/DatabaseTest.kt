package com.smp.droidready

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.smp.droidready.data.local.DroidReadyDatabase
import com.smp.droidready.data.local.RoomContentDataSource
import com.smp.droidready.data.preferences.PreferencesStore
import com.smp.droidready.data.repository.StudyRepositoryImpl
import com.smp.droidready.domain.model.Level
import com.smp.droidready.domain.model.Question
import com.smp.droidready.domain.model.QuizQuestion
import com.smp.droidready.domain.model.StudyContent
import com.smp.droidready.domain.model.Topic
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Runs against real SQLite and DataStore, using throwaway files. */
@RunWith(AndroidJUnit4::class)
class DatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database =
        Room.inMemoryDatabaseBuilder(context, DroidReadyDatabase::class.java).build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fileName = "test-${UUID.randomUUID()}"
    private val dataStore =
        PreferenceDataStoreFactory.create(scope = scope) { context.preferencesDataStoreFile(fileName) }
    private val preferences = PreferencesStore(dataStore)
    private val content = RoomContentDataSource(database.contentDao())
    private val study = StudyRepositoryImpl(database.questionStateDao(), preferences) { 500L }

    @After
    fun tearDown() {
        database.close()
        scope.cancel()
        context.preferencesDataStoreFile(fileName).delete()
    }

    private fun version(vararg questionIds: String, answer: String = "a") = StudyContent(
        topics = listOf(Topic("t", 1, "T", "notes")),
        questions = questionIds.map { Question(it, "t", "$it?", answer, Level.Medium) },
        quiz = listOf(QuizQuestion("z", "t", "?", "code", listOf("x, y", "\"q\""), 1, "why", bugLines = listOf(1))),
    )

    @Test
    fun contentRoundTripsThroughRoom() = runBlocking {
        content.replace(version("b", "a"))
        assertEquals(version("b", "a"), content.content.first())
    }

    @Test
    fun replacingContentKeepsUserState() = runBlocking {
        content.replace(version("keep", "removed"))
        study.setBookmarked("keep", true)
        study.rateQuestion("keep", mastered = true, today = 1)
        study.setBookmarked("removed", true)

        content.replace(version("keep", "added", answer = "edited"))

        val saved = content.content.first()
        assertEquals(listOf("keep", "added"), saved.questions.map { it.id })
        assertEquals("edited", saved.questions.first().answer)
        val progress = study.progress.first()
        assertEquals(setOf("keep"), progress.mastered)
        // Kept even though the question is gone, in case it returns.
        assertEquals(setOf("keep", "removed"), progress.bookmarks)
    }

    @Test
    fun ratingAndBookmarkDoNotOverwriteEachOther() = runBlocking {
        study.setBookmarked("q", true)
        study.rateQuestion("q", mastered = false, today = 1)
        val row = database.questionStateDao().observeAll().first().single()
        assertTrue(row.isBookmarked)
        assertEquals(false, row.isMastered)
        assertEquals(500L, row.lastReviewed)
        assertEquals(setOf("q"), study.progress.first().learning)
    }

    @Test
    fun undoPutsBackTheRatingAndKeepsTheBookmark() = runBlocking {
        study.setBookmarked("q", true)
        val unrated = study.rateQuestion("q", mastered = true, today = 1)
        study.restoreRating("q", unrated)

        val row = database.questionStateDao().observeAll().first().single()
        assertTrue(row.isBookmarked)
        assertEquals(false, row.isMastered)
        assertEquals(null, row.lastReviewed)
        assertTrue(study.progress.first().learning.isEmpty())
    }

    @Test
    fun progressFromTheOldVersionMovesIntoRoomOnce() = runBlocking {
        dataStore.edit {
            it[stringSetPreferencesKey("learned")] = setOf("known")
            it[stringSetPreferencesKey("learning")] = setOf("unsure")
            it[stringSetPreferencesKey("bookmarks")] = setOf("known", "marked")
        }

        val progress = study.progress.first()

        assertEquals(setOf("known"), progress.mastered)
        assertEquals(setOf("unsure"), progress.learning)
        assertEquals(setOf("known", "marked"), progress.bookmarks)
        assertTrue(preferences.legacyQuestionState().isEmpty)
    }
}
