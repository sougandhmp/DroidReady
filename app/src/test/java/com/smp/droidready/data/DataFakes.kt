package com.smp.droidready.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.smp.droidready.data.local.ContentDao
import com.smp.droidready.data.local.QuestionEntity
import com.smp.droidready.data.local.QuestionStateDao
import com.smp.droidready.data.local.QuestionStateEntity
import com.smp.droidready.data.local.QuizQuestionEntity
import com.smp.droidready.data.local.TopicEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * The question_state table in memory. The transactions under test are the real ones from
 * [QuestionStateDao]; only the single queries are replaced. The SQL itself is tested on a
 * device, in DatabaseTest.
 */
class FakeQuestionStateDao : QuestionStateDao() {
    val rows = MutableStateFlow<Map<String, QuestionStateEntity>>(emptyMap())

    /** Thrown by the next insert, as a full disk would. */
    var insertFailure: Exception? = null

    override fun observeAll(): Flow<List<QuestionStateEntity>> = rows.map { it.values.toList() }

    override suspend fun insertMissing(states: List<QuestionStateEntity>) {
        insertFailure?.let {
            insertFailure = null
            throw it
        }
        rows.update { current -> states.associateBy { it.questionId } + current }
    }

    override suspend fun find(id: String) = rows.value[id]

    override suspend fun updateRating(id: String, mastered: Boolean, time: Long?) = change(id) {
        it.copy(isMastered = mastered, lastReviewed = time)
    }

    override suspend fun updateBookmark(id: String, bookmarked: Boolean) = change(id) {
        it.copy(isBookmarked = bookmarked)
    }

    private fun change(id: String, change: (QuestionStateEntity) -> QuestionStateEntity) {
        rows.update { current ->
            current[id]?.let { current + (id to change(it)) } ?: current
        }
    }
}

/** The content tables in memory, with the real [ContentDao] transactions. */
class FakeContentDao : ContentDao() {
    private val topicRows = linkedMapOf<String, TopicEntity>()
    private val questionRows = linkedMapOf<String, QuestionEntity>()
    private val quizRows = linkedMapOf<String, QuizQuestionEntity>()
    private val changed = MutableStateFlow(0)

    /** How many ids each delete was given. */
    val deleteSizes = mutableListOf<Int>()

    override fun changes(): Flow<Int> = changed.map { topicRows.size }

    override suspend fun topicCount() = topicRows.size

    override suspend fun topics() = topicRows.values.sortedBy { it.number }

    override suspend fun questions() = questionRows.values.sortedBy { it.position }

    override suspend fun quiz() = quizRows.values.sortedBy { it.position }

    override suspend fun upsertTopics(topics: List<TopicEntity>) {
        topics.forEach { topicRows[it.id] = it }
        changed.update { it + 1 }
    }

    override suspend fun upsertQuestions(questions: List<QuestionEntity>) {
        questions.forEach { questionRows[it.id] = it }
    }

    override suspend fun upsertQuiz(quiz: List<QuizQuestionEntity>) {
        quiz.forEach { quizRows[it.id] = it }
    }

    override suspend fun topicIds() = topicRows.keys.toList()

    override suspend fun questionIds() = questionRows.keys.toList()

    override suspend fun quizIds() = quizRows.keys.toList()

    override suspend fun deleteTopics(ids: List<String>) = delete(topicRows, ids)

    override suspend fun deleteQuestions(ids: List<String>) = delete(questionRows, ids)

    override suspend fun deleteQuiz(ids: List<String>) = delete(quizRows, ids)

    private fun delete(table: MutableMap<String, *>, ids: List<String>) {
        deleteSizes += ids.size
        ids.forEach { table.remove(it) }
    }
}

/** A preferences file that can't be read or written. */
class BrokenDataStore(
    private val readFailure: Throwable? = null,
    private val writeFailure: Throwable? = null,
) : DataStore<Preferences> {
    override val data: Flow<Preferences> = flow {
        readFailure?.let { throw it }
        emit(emptyPreferences())
    }

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        writeFailure?.let { throw it }
        return transform(emptyPreferences())
    }
}
