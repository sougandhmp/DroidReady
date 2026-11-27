package com.smp.droidready.domain.usecase

import javax.inject.Inject
import com.smp.droidready.domain.model.Rating
import com.smp.droidready.domain.model.StudyProgress
import com.smp.droidready.domain.repository.WidgetUpdater
import com.smp.droidready.domain.repository.StudyRepository
import kotlinx.coroutines.flow.Flow

/** Today's day number. Injected so tests control the date. */
fun interface Today {
    operator fun invoke(): Long
}

class ObserveProgressUseCase @Inject constructor(private val repository: StudyRepository) {
    operator fun invoke(): Flow<StudyProgress> = repository.progress
}

class RateQuestionUseCase @Inject constructor(
    private val repository: StudyRepository,
    private val today: Today,
    private val widgets: WidgetUpdater,
) {
    suspend operator fun invoke(id: String, mastered: Boolean): Rating =
        repository.rateQuestion(id, mastered, today()).also { widgets.refresh() }
}

class UndoRatingUseCase @Inject constructor(private val repository: StudyRepository) {
    suspend operator fun invoke(id: String, previous: Rating) = repository.restoreRating(id, previous)
}

class SetBookmarkUseCase @Inject constructor(private val repository: StudyRepository) {
    suspend operator fun invoke(id: String, bookmarked: Boolean) =
        repository.setBookmarked(id, bookmarked)
}

class RecordQuizAnswerUseCase @Inject constructor(
    private val repository: StudyRepository,
    private val today: Today,
    private val widgets: WidgetUpdater,
) {
    suspend operator fun invoke(id: String, correct: Boolean) {
        repository.recordQuizAnswer(id, correct, today())
        widgets.refresh()
    }
}

class SetTopicDoneUseCase @Inject constructor(private val repository: StudyRepository) {
    suspend operator fun invoke(id: String, done: Boolean) = repository.setTopicDone(id, done)
}

/** Saves where the user is in a topic's notes, so the reader can offer to resume there. */
class SaveReadingPositionUseCase @Inject constructor(private val repository: StudyRepository) {
    suspend operator fun invoke(topicId: String, block: Int) =
        repository.setReadingPosition(topicId, block.coerceAtLeast(0))
}

class SetChecklistItemUseCase @Inject constructor(private val repository: StudyRepository) {
    suspend operator fun invoke(topicId: String, text: String, checked: Boolean) =
        repository.setItemChecked(key(topicId, text), checked)

    companion object {
        fun key(topicId: String, text: String) = "$topicId:$text"
    }
}

class OpenTopicUseCase @Inject constructor(private val repository: StudyRepository) {
    suspend operator fun invoke(id: String) = repository.setLastTopic(id)
}
