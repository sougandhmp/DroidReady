package com.smp.droidready.data.repository

import javax.inject.Inject
import javax.inject.Singleton
import com.smp.droidready.data.local.QuestionStateDao
import com.smp.droidready.data.local.QuestionStateEntity
import com.smp.droidready.data.preferences.PreferencesStore
import com.smp.droidready.domain.model.Rating
import com.smp.droidready.domain.model.StudyProgress
import com.smp.droidready.domain.repository.StudyRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Per-question state lives in Room; totals and checklists live in preferences. */
@Singleton
class StudyRepositoryImpl @Inject constructor(
    private val states: QuestionStateDao,
    private val preferences: PreferencesStore,
    private val time: TimeSource,
) : StudyRepository {
    private val migration = Mutex()
    private var migrated = false

    override val progress: Flow<StudyProgress> =
        combine(preferences.totals, states.observeAll()) { totals, rows ->
            totals.copy(
                mastered = rows.filter { it.isMastered }.mapTo(mutableSetOf()) { it.questionId },
                learning = rows.filter { !it.isMastered && it.lastReviewed != null }
                    .mapTo(mutableSetOf()) { it.questionId },
                bookmarks = rows.filter { it.isBookmarked }.mapTo(mutableSetOf()) { it.questionId },
            )
        }.onStart { migrateLegacyState() }

    override suspend fun rateQuestion(id: String, mastered: Boolean, today: Long): Rating {
        migrateLegacyState()
        val before = states.rate(id, mastered, time.now())
        preferences.recordActivity(today, id)
        return Rating(before.isMastered, before.lastReviewed)
    }

    override suspend fun restoreRating(id: String, rating: Rating) {
        states.rate(id, rating.mastered, rating.reviewedAt)
    }

    override suspend fun setBookmarked(id: String, bookmarked: Boolean) {
        migrateLegacyState()
        states.setBookmarked(id, bookmarked)
    }

    override suspend fun recordQuizAnswer(id: String, correct: Boolean, today: Long) =
        preferences.recordQuizAnswer(id, correct, today)

    override suspend fun setTopicDone(id: String, done: Boolean) =
        preferences.setTopicDone(id, done)

    override suspend fun setItemChecked(key: String, checked: Boolean) =
        preferences.setItemChecked(key, checked)

    override suspend fun setLastTopic(id: String) = preferences.setLastTopic(id)

    override suspend fun setReadingPosition(topicId: String, block: Int) =
        preferences.setReadingPosition(topicId, block)

    /**
     * Moves progress saved by earlier versions into Room, once. Old entries are removed
     * only after Room has them, and existing rows are never overwritten.
     */
    private suspend fun migrateLegacyState() = migration.withLock {
        if (migrated) return@withLock
        val old = preferences.legacyQuestionState()
        if (!old.isEmpty) {
            val rows = (old.mastered + old.learning + old.bookmarks).map { id ->
                val mastered = id in old.mastered
                QuestionStateEntity(
                    questionId = id,
                    isBookmarked = id in old.bookmarks,
                    isMastered = mastered,
                    // The old format kept no time. Zero means "reviewed, time unknown".
                    lastReviewed = if (mastered || id in old.learning) 0L else null,
                )
            }
            states.insertMissing(rows)
            preferences.clearLegacyQuestionState()
        }
        migrated = true
    }
}
