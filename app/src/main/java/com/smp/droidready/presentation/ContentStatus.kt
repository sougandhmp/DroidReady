package com.smp.droidready.presentation

import com.smp.droidready.domain.model.Tracks
import com.smp.droidready.domain.model.StudyContent
import com.smp.droidready.domain.model.StudyProgress
import com.smp.droidready.domain.model.SyncError
import com.smp.droidready.domain.model.SyncStatus
import com.smp.droidready.domain.model.Topic

/** Whether content is on its way, shown while a screen has nothing else to show. */
data class ContentStatus(
    /** False until the saved content has been read. */
    val loaded: Boolean = false,
    val syncing: Boolean = false,
    val error: SyncError? = null,
) {
    val busy: Boolean get() = !loaded || syncing

    fun with(status: SyncStatus) = copy(
        syncing = status is SyncStatus.Syncing,
        error = (status as? SyncStatus.Failed)?.error,
    )
}

data class TopicProgress(
    val id: String,
    val title: String,
    val mastered: Int,
    val questionCount: Int,
    val notesRead: Boolean,
) {
    /** Topics with questions are measured by questions learned, the rest by "mark as done". */
    val fraction: Float
        get() = when {
            questionCount > 0 -> mastered / questionCount.toFloat()
            notesRead -> 1f
            else -> 0f
        }

    companion object {
        /** With a [track], counts only that track's questions. */
        fun of(
            topic: Topic,
            content: StudyContent,
            progress: StudyProgress,
            track: String? = null,
        ): TopicProgress {
            val questions = content.questionsFor(topic.id).filter { Tracks.matches(it, track) }
            return TopicProgress(
                id = topic.id,
                title = topic.title,
                mastered = questions.count { it.id in progress.mastered },
                questionCount = questions.size,
                notesRead = topic.id in progress.doneTopics,
            )
        }
    }
}
