package com.smp.droidready.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

data class ContentSnapshot(
    val topics: List<TopicEntity>,
    val questions: List<QuestionEntity>,
    val quiz: List<QuizQuestionEntity>,
)

@Dao
abstract class ContentDao {
    /** Emits after every content change. Used only as a signal to read a [snapshot]. */
    @Query("SELECT COUNT(*) FROM topics")
    abstract fun changes(): Flow<Int>

    @Query("SELECT COUNT(*) FROM topics")
    abstract suspend fun topicCount(): Int

    @Query("SELECT * FROM topics ORDER BY number")
    protected abstract suspend fun topics(): List<TopicEntity>

    @Query("SELECT * FROM questions ORDER BY position")
    protected abstract suspend fun questions(): List<QuestionEntity>

    @Query("SELECT * FROM quiz_questions ORDER BY position")
    protected abstract suspend fun quiz(): List<QuizQuestionEntity>

    /** Reads all three tables at one moment, so they always belong to the same version. */
    @Transaction
    open suspend fun snapshot() = ContentSnapshot(topics(), questions(), quiz())

    @Upsert
    protected abstract suspend fun upsertTopics(topics: List<TopicEntity>)

    @Upsert
    protected abstract suspend fun upsertQuestions(questions: List<QuestionEntity>)

    @Upsert
    protected abstract suspend fun upsertQuiz(quiz: List<QuizQuestionEntity>)

    @Query("SELECT id FROM topics")
    protected abstract suspend fun topicIds(): List<String>

    @Query("SELECT id FROM questions")
    protected abstract suspend fun questionIds(): List<String>

    @Query("SELECT id FROM quiz_questions")
    protected abstract suspend fun quizIds(): List<String>

    @Query("DELETE FROM topics WHERE id IN (:ids)")
    protected abstract suspend fun deleteTopics(ids: List<String>)

    @Query("DELETE FROM questions WHERE id IN (:ids)")
    protected abstract suspend fun deleteQuestions(ids: List<String>)

    @Query("DELETE FROM quiz_questions WHERE id IN (:ids)")
    protected abstract suspend fun deleteQuiz(ids: List<String>)

    /** Makes the content tables match [new], all or nothing. */
    @Transaction
    open suspend fun replace(new: ContentSnapshot) {
        upsertTopics(new.topics)
        upsertQuestions(new.questions)
        upsertQuiz(new.quiz)
        // Chunked because older SQLite versions limit the number of query parameters.
        (topicIds() - new.topics.map { it.id }.toSet()).chunked(CHUNK).forEach { deleteTopics(it) }
        (questionIds() - new.questions.map { it.id }.toSet()).chunked(CHUNK)
            .forEach { deleteQuestions(it) }
        (quizIds() - new.quiz.map { it.id }.toSet()).chunked(CHUNK).forEach { deleteQuiz(it) }
    }

    private companion object {
        const val CHUNK = 500
    }
}
