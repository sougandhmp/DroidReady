package com.smp.droidready.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class QuestionStateDao {
    @Query("SELECT * FROM question_state")
    abstract fun observeAll(): Flow<List<QuestionStateEntity>>

    /** Adds rows for questions that have no state yet, leaving existing rows alone. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertMissing(states: List<QuestionStateEntity>)

    @Query("SELECT * FROM question_state WHERE questionId = :id")
    protected abstract suspend fun find(id: String): QuestionStateEntity?

    @Query("UPDATE question_state SET isMastered = :mastered, lastReviewed = :time WHERE questionId = :id")
    protected abstract suspend fun updateRating(id: String, mastered: Boolean, time: Long?)

    @Query("UPDATE question_state SET isBookmarked = :bookmarked WHERE questionId = :id")
    protected abstract suspend fun updateBookmark(id: String, bookmarked: Boolean)

    @Transaction
    open suspend fun rate(id: String, mastered: Boolean, time: Long?): QuestionStateEntity {
        insertMissing(listOf(QuestionStateEntity(id)))
        val before = checkNotNull(find(id))
        updateRating(id, mastered, time)
        return before
    }

    @Transaction
    open suspend fun setBookmarked(id: String, bookmarked: Boolean) {
        insertMissing(listOf(QuestionStateEntity(id)))
        updateBookmark(id, bookmarked)
    }
}
