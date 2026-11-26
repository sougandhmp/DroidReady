package com.smp.droidready.presentation.topic

import com.smp.droidready.domain.usecase.SetBookmarkUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import com.smp.droidready.presentation.navigation.TopicKey
import com.smp.droidready.domain.model.Tracks
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.smp.droidready.domain.model.Level
import com.smp.droidready.domain.model.Question
import com.smp.droidready.domain.usecase.ObserveContentUseCase
import com.smp.droidready.domain.usecase.ObserveProgressUseCase
import com.smp.droidready.domain.usecase.ObserveSyncStatusUseCase
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.presentation.ContentStatus
import com.smp.droidready.presentation.TopicProgress
import com.smp.droidready.presentation.mvi.MviViewModel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class TopicState(
    val status: ContentStatus = ContentStatus(),
    /** Null while loading, or if an update removed the topic. */
    val topic: TopicProgress? = null,
    val questions: List<Question> = emptyList(),
    val mastered: Set<String> = emptySet(),
    val bookmarks: Set<String> = emptySet(),
    val hasQuiz: Boolean = false,
    val filter: Level? = null,
    val track: String? = null,
) {
    val tracks get() = Tracks.of(questions)
    val shownQuestions
        get() = questions.filter {
            (filter == null || it.level == filter) && Tracks.matches(it, track)
        }
    val hasLevels get() = questions.any { it.level != null }
}

sealed interface TopicIntent {
    data class FilterChanged(val level: Level?) : TopicIntent
    data class TrackChanged(val track: String?) : TopicIntent
    data class QuestionClicked(val id: String) : TopicIntent
    data class BookmarkChanged(val id: String, val bookmarked: Boolean) : TopicIntent
    data object PracticeClicked : TopicIntent
    data object NotesClicked : TopicIntent
    data object BackClicked : TopicIntent
    data object Retry : TopicIntent
}

sealed interface TopicEffect {
    data class OpenQuestion(val id: String, val level: Level?, val track: String?) : TopicEffect
    data class OpenQuiz(val topicId: String, val track: String?) : TopicEffect
    data class OpenNotes(val topicId: String) : TopicEffect
    data object Close : TopicEffect
}

@HiltViewModel(assistedFactory = TopicViewModel.Factory::class)
class TopicViewModel @AssistedInject constructor(
    @Assisted private val key: TopicKey,
    private val savedState: SavedStateHandle,
    observeContent: ObserveContentUseCase,
    observeProgress: ObserveProgressUseCase,
    observeSyncStatus: ObserveSyncStatusUseCase,
    private val syncContent: SyncContentUseCase,
    private val setBookmark: SetBookmarkUseCase,
) : MviViewModel<TopicState, TopicIntent, TopicEffect>(
    TopicState(
        filter = savedState.get<String>(FILTER)?.let(Level::of),
        // The key gives the starting track; an empty string means the user chose "All".
        track = (savedState.get<String>(TRACK) ?: key.track)?.ifEmpty { null },
    )
) {
    private val topicId: String = key.topicId

    init {
        viewModelScope.launch {
            combine(observeContent(), observeProgress(), ::Pair).collect { (content, progress) ->
                reduce {
                    copy(
                        status = status.copy(loaded = true),
                        topic = content.topic(topicId)
                            ?.let { TopicProgress.of(it, content, progress) },
                        questions = content.questionsFor(topicId),
                        mastered = progress.mastered,
                        bookmarks = progress.bookmarks,
                        hasQuiz = content.quiz.any { it.topicId == topicId },
                    )
                }
            }
        }
        viewModelScope.launch {
            observeSyncStatus().collect { reduce { copy(status = status.with(it)) } }
        }
    }

    override fun onIntent(intent: TopicIntent) {
        when (intent) {
            is TopicIntent.FilterChanged -> {
                savedState[FILTER] = intent.level?.name
                reduce { copy(filter = intent.level) }
            }
            is TopicIntent.TrackChanged -> {
                savedState[TRACK] = intent.track.orEmpty()
                reduce { copy(track = intent.track) }
            }
            is TopicIntent.QuestionClicked ->
                send(TopicEffect.OpenQuestion(intent.id, current.filter, current.track))
            is TopicIntent.BookmarkChanged -> viewModelScope.launch {
                setBookmark(intent.id, intent.bookmarked)
            }
            TopicIntent.PracticeClicked -> send(TopicEffect.OpenQuiz(topicId, current.track))
            TopicIntent.NotesClicked -> send(TopicEffect.OpenNotes(topicId))
            TopicIntent.BackClicked -> send(TopicEffect.Close)
            TopicIntent.Retry -> viewModelScope.launch { syncContent(requested = true) }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(key: TopicKey): TopicViewModel
    }

    private companion object {
        const val FILTER = "filter"
        const val TRACK = "track"
    }
}
