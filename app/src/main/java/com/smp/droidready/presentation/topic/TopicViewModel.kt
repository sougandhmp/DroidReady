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
    /** Questions marked "Still learning". */
    val learning: Set<String> = emptySet(),
    val bookmarks: Set<String> = emptySet(),
    val hasQuiz: Boolean = false,
    /** The levels to show. Empty shows every level. */
    val levels: Set<Level> = emptySet(),
    val track: String? = null,
) {
    /** The one level chosen, or null for none or several. Kept for code that takes a single level. */
    val filter: Level? get() = levels.singleOrNull()
    val tracks get() = Tracks.of(questions)
    val shownQuestions get() = questions.filter { matchesLevel(it) && Tracks.matches(it, track) }

    /** How many filters are on: the track counts as one, and each level as one. */
    val activeFilters: Int get() = levels.size + if (track != null) 1 else 0

    /** What choosing [track] would show with the levels kept, so the sheet can say before a tap. */
    fun countForTrack(track: String?): Int =
        questions.count { matchesLevel(it) && Tracks.matches(it, track) }

    /** How many questions of [level] the current track has. */
    fun countForLevel(level: Level): Int =
        questions.count { it.level == level && Tracks.matches(it, track) }

    private fun matchesLevel(question: Question) = levels.isEmpty() || question.level in levels
    val hasLevels get() = questions.any { it.level != null }
}

sealed interface TopicIntent {
    /** Shows only [level], or every level for null. */
    data class FilterChanged(val level: Level?) : TopicIntent
    /** Adds [level] to the levels shown, or takes it away. */
    data class LevelToggled(val level: Level) : TopicIntent
    /** Clears the track and every level. */
    data object FiltersCleared : TopicIntent
    data class TrackChanged(val track: String?) : TopicIntent
    data class QuestionClicked(val id: String) : TopicIntent
    data class BookmarkChanged(val id: String, val bookmarked: Boolean) : TopicIntent
    data object PracticeClicked : TopicIntent
    data object NotesClicked : TopicIntent
    data object BackClicked : TopicIntent
    data object Retry : TopicIntent
}

sealed interface TopicEffect {
    /** [levels] narrows the questions stepped through; [level] is the single one, if only one. */
    data class OpenQuestion(
        val id: String,
        val level: Level?,
        val track: String?,
        val levels: Set<Level> = setOfNotNull(level),
    ) : TopicEffect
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
        // Saved as names joined by commas; one name is what earlier versions saved.
        levels = savedState.get<String>(FILTER).orEmpty().split(',')
            .mapNotNull { Level.of(it) }.toSet(),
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
                        learning = progress.learning,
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
            is TopicIntent.FilterChanged -> setLevels(setOfNotNull(intent.level))
            is TopicIntent.LevelToggled -> setLevels(
                if (intent.level in current.levels) current.levels - intent.level
                else current.levels + intent.level
            )
            TopicIntent.FiltersCleared -> {
                setLevels(emptySet())
                savedState[TRACK] = ""
                reduce { copy(track = null) }
            }
            is TopicIntent.TrackChanged -> {
                savedState[TRACK] = intent.track.orEmpty()
                reduce { copy(track = intent.track) }
            }
            is TopicIntent.QuestionClicked ->
                send(TopicEffect.OpenQuestion(intent.id, current.filter, current.track, current.levels))
            is TopicIntent.BookmarkChanged -> viewModelScope.launch {
                setBookmark(intent.id, intent.bookmarked)
            }
            TopicIntent.PracticeClicked -> send(TopicEffect.OpenQuiz(topicId, current.track))
            TopicIntent.NotesClicked -> send(TopicEffect.OpenNotes(topicId))
            TopicIntent.BackClicked -> send(TopicEffect.Close)
            TopicIntent.Retry -> viewModelScope.launch { syncContent(requested = true) }
        }
    }

    private fun setLevels(levels: Set<Level>) {
        // In a fixed order, so the saved value doesn't depend on the order of taps.
        savedState[FILTER] = Level.entries.filter { it in levels }.joinToString(",") { it.name }
            .ifEmpty { null }
        reduce { copy(levels = levels) }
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
