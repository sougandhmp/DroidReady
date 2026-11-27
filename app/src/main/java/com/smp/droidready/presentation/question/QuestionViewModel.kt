package com.smp.droidready.presentation.question

import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import com.smp.droidready.presentation.navigation.QuestionKey
import com.smp.droidready.domain.model.Tracks
import com.smp.droidready.presentation.ProblemReport
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.smp.droidready.domain.model.Level
import com.smp.droidready.domain.model.Question
import com.smp.droidready.domain.model.Rating
import com.smp.droidready.domain.usecase.UndoRatingUseCase
import com.smp.droidready.presentation.ReportReason
import com.smp.droidready.domain.model.StudyContent
import com.smp.droidready.domain.model.TextSize
import com.smp.droidready.domain.usecase.ObserveContentUseCase
import com.smp.droidready.domain.usecase.ObserveProgressUseCase
import com.smp.droidready.domain.usecase.ObserveSettingsUseCase
import com.smp.droidready.domain.usecase.ObserveSyncStatusUseCase
import com.smp.droidready.domain.usecase.RateQuestionUseCase
import com.smp.droidready.domain.usecase.SetBookmarkUseCase
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.presentation.ContentStatus
import com.smp.droidready.presentation.mvi.MviViewModel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class QuestionState(
    val status: ContentStatus = ContentStatus(),
    val question: Question? = null,
    val topicTitle: String = "",
    val position: Int = 0,
    val total: Int = 0,
    val revealed: Boolean = false,
    val bookmarked: Boolean = false,
    val textSize: TextSize = TextSize.Default,
    /** The setting that opens every detail with the answer. */
    val showAllDetails: Boolean = false,
    /** The sections the user opened or closed on this question, or null if untouched. */
    val chosenDetails: Set<Detail>? = null,
    /** The rating just given, while it can still be undone. */
    val undo: RatingUndo? = null,
    val reporting: Boolean = false,
) {
    /** The sections this question has something to show in. */
    val details: List<Detail>
        get() = Detail.entries.filter {
            when (it) {
                Detail.Why -> question?.whyAsked != null
                Detail.Mistake -> question?.commonMistake != null
                Detail.FollowUp -> question?.followUp != null
                Detail.About -> true
            }
        }

    /** Every section starts closed, unless the user wants everything open. */
    val openDetails: Set<Detail>
        get() = chosenDetails ?: if (showAllDetails) Detail.entries.toSet() else emptySet()

    val allOpen: Boolean get() = openDetails.containsAll(details)
}

/** The "Go deeper" sections under an answer, in order. */
enum class Detail { Why, Mistake, FollowUp, About }

data class RatingUndo(val questionId: String, val mastered: Boolean, val previous: Rating)

sealed interface QuestionIntent {
    data object Reveal : QuestionIntent
    data object ToggleBookmark : QuestionIntent
    data class Rate(val mastered: Boolean) : QuestionIntent
    data object BackClicked : QuestionIntent
    data object ReportProblem : QuestionIntent
    data object ReportDismissed : QuestionIntent
    data class ReportSubmitted(val reason: ReportReason, val details: String) : QuestionIntent
    data class ToggleDetail(val detail: Detail) : QuestionIntent
    data object ToggleAllDetails : QuestionIntent
    data object UndoRating : QuestionIntent
    data object UndoExpired : QuestionIntent
    data object Retry : QuestionIntent
}

sealed interface QuestionEffect {
    data object Close : QuestionEffect
    data class OpenLink(val url: String) : QuestionEffect
}

/** Steps through a topic's questions, filtered as the list it came from was. */
@HiltViewModel(assistedFactory = QuestionViewModel.Factory::class)
class QuestionViewModel @AssistedInject constructor(
    @Assisted private val key: QuestionKey,
    private val savedState: SavedStateHandle,
    observeContent: ObserveContentUseCase,
    observeProgress: ObserveProgressUseCase,
    observeSettings: ObserveSettingsUseCase,
    observeSyncStatus: ObserveSyncStatusUseCase,
    private val rateQuestion: RateQuestionUseCase,
    private val undoRating: UndoRatingUseCase,
    private val setBookmark: SetBookmarkUseCase,
    private val syncContent: SyncContentUseCase,
) : MviViewModel<QuestionState, QuestionIntent, QuestionEffect>(
    QuestionState(
        revealed = savedState[REVEALED] ?: false,
        chosenDetails = savedState.get<String>(DETAILS)?.let { saved ->
            saved.split(',').mapNotNull { name -> Detail.entries.firstOrNull { it.name == name } }
                .toSet()
        },
    )
) {
    private val levels: Set<Level> = key.levels.toSet().ifEmpty { setOfNotNull(key.level) }
    private val track = key.track
    private var content = StudyContent()
    private var bookmarks = emptySet<String>()

    private var currentId: String
        get() = savedState[CURRENT] ?: key.questionId
        set(value) {
            savedState[CURRENT] = value
        }

    init {
        viewModelScope.launch {
            combine(observeContent(), observeProgress(), observeSettings(), ::Triple)
                .collect { (newContent, progress, settings) ->
                    content = newContent
                    bookmarks = progress.bookmarks
                    reduce {
                        copy(
                            status = status.copy(loaded = true),
                            textSize = settings.textSize,
                            showAllDetails = settings.showAllDetails,
                        )
                    }
                    show()
                }
        }
        viewModelScope.launch {
            observeSyncStatus().collect { reduce { copy(status = status.with(it)) } }
        }
    }

    override fun onIntent(intent: QuestionIntent) {
        when (intent) {
            QuestionIntent.Reveal -> setRevealed(true)
            QuestionIntent.ToggleBookmark -> {
                val id = current.question?.id ?: return
                val bookmarked = !current.bookmarked
                viewModelScope.launch { setBookmark(id, bookmarked) }
            }
            is QuestionIntent.Rate -> rate(intent.mastered)
            QuestionIntent.BackClicked -> send(QuestionEffect.Close)
            QuestionIntent.ReportProblem -> reduce { copy(reporting = true) }
            QuestionIntent.ReportDismissed -> reduce { copy(reporting = false) }
            is QuestionIntent.ReportSubmitted -> current.question?.let {
                reduce { copy(reporting = false) }
                val url = ProblemReport.url(
                    it.id, current.topicTitle, it.text, intent.reason, intent.details,
                )
                send(QuestionEffect.OpenLink(url))
            }
            is QuestionIntent.ToggleDetail -> {
                val open = current.openDetails
                chooseDetails(
                    if (intent.detail in open) open - intent.detail else open + intent.detail
                )
            }
            QuestionIntent.ToggleAllDetails ->
                chooseDetails(if (current.allOpen) emptySet() else Detail.entries.toSet())
            QuestionIntent.UndoRating -> undo()
            QuestionIntent.UndoExpired -> reduce { copy(undo = null) }
            QuestionIntent.Retry -> viewModelScope.launch { syncContent(requested = true) }
        }
    }

    private fun rate(mastered: Boolean) {
        val id = current.question?.id ?: return
        val list = list()
        val next = list.getOrNull(list.indexOfFirst { it.id == id } + 1)
        // Move on first: the save can finish at once, and its undo must outlast the move.
        reduce { copy(undo = null) }
        if (next != null) moveTo(next.id, revealed = false)
        viewModelScope.launch {
            val previous = rateQuestion(id, mastered)
            // Closing waits for the save, which closing would otherwise cancel.
            if (next == null) {
                send(QuestionEffect.Close)
            } else {
                reduce { copy(undo = RatingUndo(id, mastered, previous)) }
            }
        }
    }

    /** Restores the old rating and goes back to the answer that was rated. */
    private fun undo() {
        val undo = current.undo ?: return
        reduce { copy(undo = null) }
        viewModelScope.launch { undoRating(undo.questionId, undo.previous) }
        moveTo(undo.questionId, revealed = true)
    }

    private fun moveTo(id: String, revealed: Boolean) {
        currentId = id
        chooseDetails(null)
        setRevealed(revealed)
        show()
    }

    private fun chooseDetails(details: Set<Detail>?) {
        savedState[DETAILS] = details?.joinToString(",") { it.name }
        reduce { copy(chosenDetails = details) }
    }

    private fun list(): List<Question> {
        val question = content.questions.firstOrNull { it.id == currentId } ?: return emptyList()
        return content.questionsFor(question.topicId)
            .filter { (levels.isEmpty() || it.level in levels) && Tracks.matches(it, track) }
            .ifEmpty { listOf(question) }
    }

    private fun show() {
        val list = list()
        val index = list.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        val question = list.getOrNull(index)
        reduce {
            copy(
                question = question,
                topicTitle = content.topic(question?.topicId)?.title.orEmpty(),
                position = index + 1,
                total = list.size,
                bookmarked = question?.id in bookmarks,
            )
        }
    }

    private fun setRevealed(revealed: Boolean) {
        savedState[REVEALED] = revealed
        reduce { copy(revealed = revealed) }
    }

    @AssistedFactory
    interface Factory {
        fun create(key: QuestionKey): QuestionViewModel
    }

    private companion object {
        const val CURRENT = "currentId"
        const val REVEALED = "revealed"
        const val DETAILS = "details"
    }
}
