package com.smp.droidready.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "topics")
data class TopicEntity(
    @PrimaryKey val id: String,
    val number: Int,
    val title: String,
    val notes: String,
)

@Entity(tableName = "questions")
data class QuestionEntity(
    @PrimaryKey val id: String,
    val topicId: String,
    /** Order within the content file. */
    val position: Int,
    val text: String,
    val answer: String,
    val level: String?,
    /** A JSON array of strings. */
    @ColumnInfo(defaultValue = "[]") val tracks: String,
    val why: String?,
    val mistake: String?,
    val reviewed: String?,
    val followUp: String?,
    val code: String?,
)

@Entity(tableName = "quiz_questions")
data class QuizQuestionEntity(
    @PrimaryKey val id: String,
    val topicId: String,
    val position: Int,
    val question: String,
    val code: String?,
    /** A JSON array of strings. */
    val options: String,
    val answer: Int,
    val explanation: String,
    @ColumnInfo(defaultValue = "[]") val tracks: String,
    val kind: String?,
    val why: String?,
    val mistake: String?,
    /** A JSON array of numbers. */
    @ColumnInfo(defaultValue = "[]") val bugLines: String,
)

/**
 * What the user did with a question. It has its own table, with no foreign key to
 * [QuestionEntity], so replacing the content never deletes it. If a removed question
 * comes back, its state comes back too.
 */
@Entity(tableName = "question_state")
data class QuestionStateEntity(
    @PrimaryKey val questionId: String,
    val isBookmarked: Boolean = false,
    val isMastered: Boolean = false,
    /** When the user last rated the question, or null if only bookmarked. */
    val lastReviewed: Long? = null,
)
