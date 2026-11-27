package com.smp.droidready.presentation.quiz

import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import com.smp.droidready.presentation.navigation.QuizKey
import com.smp.droidready.presentation.ProblemReport
import com.smp.droidready.presentation.ReportReason
import kotlinx.coroutines.flow.combine
import com.smp.droidready.domain.usecase.WeakTopicsUseCase
import com.smp.droidready.domain.usecase.ObserveSettingsUseCase
import com.smp.droidready.domain.usecase.ObserveProgressUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.smp.droidready.domain.model.QuizQuestion
import com.smp.droidready.domain.model.StudyContent
import com.smp.droidready.domain.model.Tracks
import com.smp.droidready.domain.usecase.BuildQuizUseCase
import com.smp.droidready.domain.usecase.ObserveContentUseCase
import com.smp.droidready.domain.usecase.ObserveSyncStatusUseCase
import com.smp.droidready.domain.usecase.RecordQuizAnswerUseCase
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.domain.usecase.Today
import com.smp.droidready.presentation.ContentStatus
import com.smp.droidready.presentation.mvi.MviViewModel
import kotlin.random.Random
import kotlinx.coroutines.launch

data class QuizState(
    val status: ContentStatus = ContentStatus(),
    val isDaily: Boolean = true,
    val deck: List<QuizQuestion> = emptyList(),
    val topicTitles: Map<String, String> = emptyMap(),
    val index: Int = 0,
    /** The chosen option, or the line for a question answered by line. Null before answering. */
    val picked: Int? = null,
    /** The line tapped but not yet checked. */
    val line: Int? = null,
    val reporting: Boolean = false,
    val score: Int = 0,
    /** The tracks this quiz can be narrowed to. */
    val tracks: List<String> = emptyList(),
    /** Null for every track. */
    val track: String? = null,
    /** Whether each answered question was right, in deck order. */
    val answers: List<Boolean> = emptyList(),
) {
    /** Topics with wrong answers in this round, the most missed first. */
    val missedTopics: List<String>
        get() = deck.zip(answers).filterNot { it.second }
            .groupingBy { it.first.topicId }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key }

    /** The track can change only until the first answer, so a score never mixes two quizzes. */
    val canFilter: Boolean get() = tracks.isNotEmpty() && index == 0 && picked == null
    val question: QuizQuestion? get() = deck.getOrNull(index)
    val finished: Boolean get() = deck.isNotEmpty() && index >= deck.size

    /** Whether [picked] answers [question] correctly. */
    val isCorrect: Boolean
        get() {
            val question = question ?: return false
            val picked = picked ?: return false
            return if (question.answeredByLine) picked in question.bugLines
            else picked == question.answer
        }
}

sealed interface QuizIntent {
    data class Pick(val option: Int) : QuizIntent
    data class SelectLine(val line: Int) : QuizIntent
    data object CheckLine : QuizIntent
    data object Next : QuizIntent
    data object PracticeAgain : QuizIntent
    data class TrackChanged(val track: String?) : QuizIntent
    data object CloseClicked : QuizIntent
    data object ReportProblem : QuizIntent
    data object ReportDismissed : QuizIntent
    data class ReportSubmitted(val reason: ReportReason, val details: String) : QuizIntent
    data object Retry : QuizIntent
}

sealed interface QuizEffect {
    data object Close : QuizEffect
    data class OpenLink(val url: String) : QuizEffect
}

/** Daily 5 when the route has no topic, otherwise a quiz on that topic. */
@HiltViewModel(assistedFactory = QuizViewModel.Factory::class)
class QuizViewModel @AssistedInject constructor(
    @Assisted private val key: QuizKey,
    private val savedState: SavedStateHandle,
    observeContent: ObserveContentUseCase,
    observeSyncStatus: ObserveSyncStatusUseCase,
    observeProgress: ObserveProgressUseCase,
    observeSettings: ObserveSettingsUseCase,
    weakTopics: WeakTopicsUseCase,
    private val buildQuiz: BuildQuizUseCase,
    private val recordAnswer: RecordQuizAnswerUseCase,
    private val syncContent: SyncContentUseCase,
    today: Today,
) : MviViewModel<QuizState, QuizIntent, QuizEffect>(QuizState()) {
    private val topicId: String? = key.topicId
    private var content = StudyContent()
    private var focus = emptyList<String>()

    // Daily 5 stays the same all day until the user asks for another round.
    private var seed: Long = savedState[SEED]
        ?: (if (topicId == null) today() else Random.nextLong()).also { savedState[SEED] = it }

    init {
        reduce {
            copy(
                isDaily = topicId == null,
                index = savedState[INDEX] ?: 0,
                picked = savedState[PICKED],
                line = savedState[LINE],
                score = savedState[SCORE] ?: 0,
                answers = savedState.get<BooleanArray>(ANSWERS)?.toList().orEmpty(),
                // The key gives the starting track; empty means the user chose "All".
                track = (savedState.get<String>(TRACK) ?: key.track)?.ifEmpty { null },
            )
        }
        viewModelScope.launch {
            combine(observeContent(), observeProgress(), observeSettings(), ::Triple)
                .collect { (it, progress, settings) ->
                content = it
                val interviewAhead = (settings.interviewDay ?: Long.MIN_VALUE) >= today()
                focus = if (topicId == null && interviewAhead) {
                    weakTopics(it, progress)
                } else {
                    emptyList()
                }
                val tracks = Tracks.ofQuiz(
                    it.quiz.filter { question -> topicId == null || question.topicId == topicId }
                )
                reduce {
                    // A track with nothing to ask here falls back to every track.
                    val usable = if (tracks.isEmpty()) track else track?.takeIf { t -> t in tracks }
                    copy(
                        status = status.copy(loaded = true),
                        topicTitles = it.topics.associate { topic -> topic.id to topic.title },
                        tracks = tracks,
                        track = usable,
                        // A background sync must not swap questions during a quiz.
                        deck = deck.ifEmpty { newDeck(usable) },
                    )
                }
            }
        }
        viewModelScope.launch {
            observeSyncStatus().collect { reduce { copy(status = status.with(it)) } }
        }
    }

    override fun onIntent(intent: QuizIntent) {
        when (intent) {
            is QuizIntent.Pick -> if (current.question?.answeredByLine == false) pick(intent.option)
            is QuizIntent.SelectLine -> selectLine(intent.line)
            QuizIntent.CheckLine -> if (current.question?.answeredByLine == true) {
                current.line?.let(::pick)
            }
            QuizIntent.Next -> if (current.picked != null) move(current.index + 1, current.score)
            QuizIntent.PracticeAgain -> {
                seed = Random.nextLong()
                savedState[SEED] = seed
                savedState[ANSWERS] = BooleanArray(0)
                reduce { copy(deck = newDeck(track), answers = emptyList()) }
                move(0, 0)
            }
            is QuizIntent.TrackChanged -> changeTrack(intent.track)
            QuizIntent.CloseClicked -> send(QuizEffect.Close)
            QuizIntent.ReportProblem -> reduce { copy(reporting = true) }
            QuizIntent.ReportDismissed -> reduce { copy(reporting = false) }
            is QuizIntent.ReportSubmitted -> current.question?.let {
                reduce { copy(reporting = false) }
                val topic = current.topicTitles[it.topicId].orEmpty()
                val url = ProblemReport.url(
                    "quiz-${it.id}", topic, it.question, intent.reason, intent.details,
                )
                send(QuizEffect.OpenLink(url))
            }
            QuizIntent.Retry -> viewModelScope.launch { syncContent(requested = true) }
        }
    }

    private fun newDeck(track: String?) = buildQuiz(content.quiz, topicId, seed, focus, track)

    private fun changeTrack(track: String?) {
        if (!current.canFilter || track == current.track) return
        if (track != null && track !in current.tracks) return
        savedState[TRACK] = track.orEmpty()
        reduce { copy(track = track, deck = newDeck(track)) }
    }

    private fun selectLine(line: Int) {
        val question = current.question ?: return
        if (!question.answeredByLine || current.picked != null) return
        if (line !in 1..question.code.orEmpty().lines().size) return
        savedState[LINE] = line
        reduce { copy(line = line) }
    }

    private fun pick(answer: Int) {
        val question = current.question ?: return
        if (current.picked != null) return
        val correct: Boolean
        if (question.answeredByLine) {
            correct = answer in question.bugLines
        } else {
            if (answer !in question.options.indices) return
            correct = answer == question.answer
        }
        val score = current.score + if (correct) 1 else 0
        // One entry per question, so a restored quiz can't add the same answer twice.
        val answers = current.answers.take(current.index) + correct
        savedState[PICKED] = answer
        savedState[SCORE] = score
        savedState[ANSWERS] = answers.toBooleanArray()
        reduce { copy(picked = answer, score = score, answers = answers) }
        viewModelScope.launch { recordAnswer(question.id, correct) }
    }

    private fun move(index: Int, score: Int) {
        savedState[INDEX] = index
        savedState[PICKED] = null
        savedState[LINE] = null
        savedState[SCORE] = score
        reduce { copy(index = index, picked = null, line = null, score = score) }
    }

    @AssistedFactory
    interface Factory {
        fun create(key: QuizKey): QuizViewModel
    }

    private companion object {
        const val SEED = "seed"
        const val INDEX = "index"
        const val PICKED = "picked"
        const val LINE = "line"
        const val SCORE = "score"
        const val TRACK = "track"
        const val ANSWERS = "answers"
    }
}
