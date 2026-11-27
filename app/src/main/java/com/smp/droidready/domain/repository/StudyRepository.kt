package com.smp.droidready.domain.repository

import com.smp.droidready.domain.model.Rating
import com.smp.droidready.domain.model.StudyProgress
import kotlinx.coroutines.flow.Flow

interface StudyRepository {
    val progress: Flow<StudyProgress>

    /** Records the user's own rating of a question, returning the one it replaces. */
    suspend fun rateQuestion(id: String, mastered: Boolean, today: Long): Rating

    /** Puts back a rating that [rateQuestion] replaced. The day still counts as studied. */
    suspend fun restoreRating(id: String, rating: Rating)

    suspend fun setBookmarked(id: String, bookmarked: Boolean)

    suspend fun recordQuizAnswer(id: String, correct: Boolean, today: Long)

    suspend fun setTopicDone(id: String, done: Boolean)

    suspend fun setItemChecked(key: String, checked: Boolean)

    suspend fun setLastTopic(id: String)
    /** Remembers how far into a topic's notes the user got. */
    suspend fun setReadingPosition(topicId: String, block: Int)
}
