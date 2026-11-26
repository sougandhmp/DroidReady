package com.smp.droidready.presentation.saved

import com.smp.droidready.domain.usecase.SetBookmarkUseCase
import javax.inject.Inject
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.smp.droidready.domain.model.Question
import com.smp.droidready.domain.usecase.ObserveContentUseCase
import com.smp.droidready.domain.usecase.ObserveProgressUseCase
import com.smp.droidready.domain.usecase.StudyDays
import com.smp.droidready.domain.usecase.Today
import com.smp.droidready.presentation.mvi.MviViewModel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class DayActivity(val count: Int, val isToday: Boolean)

data class SavedState(
    val loaded: Boolean = false,
    val masteredCount: Int = 0,
    val streak: Int = 0,
    val quizScore: Int? = null,
    /** Monday first. */
    val week: List<DayActivity> = List(7) { DayActivity(0, false) },
    val showLearning: Boolean = false,
    val bookmarked: List<Question> = emptyList(),
    val learning: List<Question> = emptyList(),
    val topicTitles: Map<String, String> = emptyMap(),
) {
    val shown get() = if (showLearning) learning else bookmarked

    /** True when there is nothing saved and no progress to report. */
    val nothingYet: Boolean
        get() = loaded && bookmarked.isEmpty() && learning.isEmpty() && masteredCount == 0 &&
            streak == 0 && quizScore == null && week.all { it.count == 0 }
}

sealed interface SavedIntent {
    data class TabSelected(val learning: Boolean) : SavedIntent
    data class QuestionClicked(val id: String) : SavedIntent
    data class BookmarkChanged(val id: String, val bookmarked: Boolean) : SavedIntent
    data object BrowseTopics : SavedIntent
}

sealed interface SavedEffect {
    data class OpenQuestion(val id: String) : SavedEffect
    data object OpenTopics : SavedEffect
}

@HiltViewModel
class SavedViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    observeContent: ObserveContentUseCase,
    observeProgress: ObserveProgressUseCase,
    today: Today,
    private val setBookmark: SetBookmarkUseCase,
) : MviViewModel<SavedState, SavedIntent, SavedEffect>(
    SavedState(showLearning = savedState[LEARNING_TAB] ?: false)
) {
    init {
        viewModelScope.launch {
            combine(observeContent(), observeProgress(), ::Pair).collect { (content, progress) ->
                val day = today()
                // Filtering the current questions ignores state for removed ones.
                reduce {
                    copy(
                        loaded = true,
                        masteredCount = content.questions.count { it.id in progress.mastered },
                        streak = StudyDays.streak(progress.studyDays, day),
                        quizScore = progress.quizScore,
                        week = StudyDays.week(day).map {
                            DayActivity(progress.recentActivity[it] ?: 0, it == day)
                        },
                        bookmarked = content.questions.filter { it.id in progress.bookmarks },
                        learning = content.questions.filter { it.id in progress.learning },
                        topicTitles = content.topics.associate { it.id to it.title },
                    )
                }
            }
        }
    }

    override fun onIntent(intent: SavedIntent) {
        when (intent) {
            is SavedIntent.TabSelected -> {
                savedState[LEARNING_TAB] = intent.learning
                reduce { copy(showLearning = intent.learning) }
            }
            is SavedIntent.QuestionClicked -> send(SavedEffect.OpenQuestion(intent.id))
            is SavedIntent.BookmarkChanged -> viewModelScope.launch {
                setBookmark(intent.id, intent.bookmarked)
            }
            SavedIntent.BrowseTopics -> send(SavedEffect.OpenTopics)
        }
    }

    private companion object {
        const val LEARNING_TAB = "learningTab"
    }
}
