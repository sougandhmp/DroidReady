package com.smp.droidready

import com.smp.droidready.domain.model.SpeechSettings
import com.smp.droidready.domain.repository.Narrator
import com.smp.droidready.domain.repository.Narration
import com.smp.droidready.domain.repository.Passage
import com.smp.droidready.domain.model.Level
import com.smp.droidready.domain.model.Question
import com.smp.droidready.domain.model.QuizQuestion
import com.smp.droidready.domain.model.Rating
import com.smp.droidready.domain.model.Settings
import com.smp.droidready.domain.model.StudyContent
import com.smp.droidready.domain.model.StudyProgress
import com.smp.droidready.domain.model.SyncResult
import com.smp.droidready.domain.model.SyncStatus
import com.smp.droidready.domain.model.TextSize
import com.smp.droidready.domain.model.ThemeMode
import com.smp.droidready.domain.model.Topic
import com.smp.droidready.domain.repository.BackgroundSync
import com.smp.droidready.domain.repository.ContentRepository
import com.smp.droidready.domain.repository.NetworkMonitor
import com.smp.droidready.domain.repository.ReminderScheduler
import com.smp.droidready.domain.repository.WidgetUpdater
import com.smp.droidready.domain.repository.SettingsRepository
import com.smp.droidready.domain.repository.StudyRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

val sampleContent = StudyContent(
    topics = listOf(
        Topic("kotlin", 1, "Kotlin", "# Kotlin\n\n### Null safety\n\nTypes are non-null."),
        Topic("notes", 2, "Notes only", "# Notes only\n\nRead me."),
    ),
    questions = listOf(
        Question("k1", "kotlin", "First?", "Alpha answer.", Level.Easy),
        Question("k2", "kotlin", "Second?", "Beta answer.", Level.Hard),
        Question("k3", "kotlin", "Third about alpha?", "Gamma.", Level.Easy),
    ),
    quiz = (1..3).map {
        // quiz1 is junior, quiz2 and quiz3 are senior.
        QuizQuestion(
            "quiz$it", "kotlin", "Q$it", null, listOf("right", "wrong"), 0, "Because.",
            tracks = listOf(if (it == 1) "junior" else "senior"),
        )
    },
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule : TestWatcher() {
    val dispatcher = UnconfinedTestDispatcher()

    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)

    override fun finished(description: Description) = Dispatchers.resetMain()
}

class FakeContentRepository(initial: StudyContent = sampleContent) : ContentRepository {
    override val content = MutableStateFlow(initial)
    override val syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    var syncCount = 0
    override val lastSynced = MutableStateFlow<Long?>(null)

    override suspend fun contentVersion() = 1

    var result: SyncResult = SyncResult.UpToDate

    override suspend fun sync(): SyncResult {
        syncCount++
        return result
    }
}

class FakeDevice : NetworkMonitor, ReminderScheduler, BackgroundSync, WidgetUpdater {
    var widgetRefreshes = 0

    override fun refresh() {
        widgetRefreshes++
    }

    var metered = false
    var reminderOn = false
    var syncOnWifiOnly: Boolean? = null

    override fun isMetered() = metered

    override fun schedule() {
        reminderOn = true
    }

    override fun cancel() {
        reminderOn = false
    }

    override fun schedule(wifiOnly: Boolean) {
        syncOnWifiOnly = wifiOnly
    }
}

class FakeStudyRepository : StudyRepository {
    override val progress = MutableStateFlow(StudyProgress())
    val quizAnswers = mutableListOf<Pair<String, Boolean>>()

    override suspend fun rateQuestion(id: String, mastered: Boolean, today: Long): Rating {
        val before = ratingOf(id)
        restoreRating(id, Rating(mastered, today))
        return before
    }

    private fun ratingOf(id: String): Rating = with(progress.value) {
        Rating(id in mastered, if (id in mastered || id in learning) 0 else null)
    }

    override suspend fun restoreRating(id: String, rating: Rating) = progress.update {
        it.copy(
            mastered = if (rating.mastered) it.mastered + id else it.mastered - id,
            learning = if (!rating.mastered && rating.reviewedAt != null) it.learning + id
            else it.learning - id,
        )
    }

    override suspend fun setBookmarked(id: String, bookmarked: Boolean) = progress.update {
        it.copy(bookmarks = if (bookmarked) it.bookmarks + id else it.bookmarks - id)
    }

    override suspend fun recordQuizAnswer(id: String, correct: Boolean, today: Long) {
        quizAnswers += id to correct
    }

    override suspend fun setTopicDone(id: String, done: Boolean) = progress.update {
        it.copy(doneTopics = if (done) it.doneTopics + id else it.doneTopics - id)
    }

    override suspend fun setItemChecked(key: String, checked: Boolean) = progress.update {
        it.copy(checkedItems = if (checked) it.checkedItems + key else it.checkedItems - key)
    }

    override suspend fun setLastTopic(id: String) = progress.update { it.copy(lastTopic = id) }
    override suspend fun setReadingPosition(topicId: String, block: Int) = progress.update {
        it.copy(readingPositions = it.readingPositions + (topicId to block))
    }
}

class FakeSettingsRepository : SettingsRepository {
    override val settings = MutableStateFlow(Settings())

    override suspend fun setName(name: String) = settings.update { it.copy(name = name) }

    override suspend fun setTargetRole(role: String) = settings.update { it.copy(targetRole = role) }

    override suspend fun setInterviewDay(day: Long?) =
        settings.update { it.copy(interviewDay = day) }

    override suspend fun setDailyReminder(enabled: Boolean) =
        settings.update { it.copy(dailyReminder = enabled) }

    override suspend fun setWifiOnly(enabled: Boolean) =
        settings.update { it.copy(wifiOnly = enabled) }

    override suspend fun setThemeMode(mode: ThemeMode) = settings.update { it.copy(themeMode = mode) }

    override suspend fun setTextSize(size: TextSize) = settings.update { it.copy(textSize = size) }

    override suspend fun setShowAllDetails(enabled: Boolean) =
        settings.update { it.copy(showAllDetails = enabled) }

    override suspend fun setSpeech(speech: SpeechSettings) = settings.update { it.copy(speech = speech) }

    override suspend fun setOnboarded() = settings.update { it.copy(onboarded = true) }
}

/** Records what it was asked to read, and lets a test move the voice along. */
class FakeNarrator : Narrator {
    override val narration = MutableStateFlow<Narration>(Narration.Idle)
    var passages = emptyList<Passage>()
    var released = false

    var voice: SpeechSettings? = null

    override fun read(passages: List<Passage>, voice: SpeechSettings) {
        this.passages = passages
        this.voice = voice
        narration.value = Narration.Reading()
    }

    override fun stop() {
        narration.value = Narration.Idle
    }

    override fun release() {
        released = true
    }
}
