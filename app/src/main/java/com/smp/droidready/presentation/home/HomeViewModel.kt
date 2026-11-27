package com.smp.droidready.presentation.home

import javax.inject.Inject
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.viewModelScope
import com.smp.droidready.domain.usecase.ObserveContentUseCase
import com.smp.droidready.domain.usecase.ObserveProgressUseCase
import com.smp.droidready.domain.usecase.ObserveSettingsUseCase
import com.smp.droidready.domain.usecase.ObserveSyncStatusUseCase
import com.smp.droidready.domain.usecase.OpenTopicUseCase
import com.smp.droidready.domain.usecase.StudyDays
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.domain.usecase.Today
import com.smp.droidready.presentation.ContentStatus
import com.smp.droidready.presentation.TopicProgress
import com.smp.droidready.presentation.mvi.MviViewModel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class HomeState(
    val status: ContentStatus = ContentStatus(),
    val name: String = "",
    val streak: Int = 0,
    val topics: List<TopicProgress> = emptyList(),
    /** The last opened topic, or the first with questions before any was opened. */
    val continueTopic: TopicProgress? = null,
    val started: Boolean = false,
    val hasQuiz: Boolean = false,
    /** True until the user has opened, rated or practised anything. */
    val firstRun: Boolean = false,
    /** Where "Start first question" goes, if the starting topic has questions. */
    val firstQuestionId: String? = null,
    val setup: Set<SetupStep> = emptySet(),
    /** Questions marked "Still learning" that are still in the content. */
    val toReview: Int = 0,
) {
    val featuredTopics: List<TopicProgress>
        get() = topics.filter { it.questionCount > 0 }.take(FEATURED)

    companion object {
        const val FEATURED = 6
    }
}

/** The optional first-run steps. [HomeState.setup] holds the ones already done. */
enum class SetupStep { InterviewDate, Level, Reminder }

sealed interface HomeIntent {
    data object StartFirstQuestionClicked : HomeIntent
    data object SetupClicked : HomeIntent

    data class TopicClicked(val id: String) : HomeIntent
    data object DailyQuizClicked : HomeIntent
    data object SeeAllClicked : HomeIntent
    data object Refresh : HomeIntent
}

sealed interface HomeEffect {
    data class OpenQuestion(val id: String) : HomeEffect
    data object OpenProfile : HomeEffect

    data class OpenTopic(val id: String) : HomeEffect
    data class OpenNotes(val id: String) : HomeEffect
    data object OpenDailyQuiz : HomeEffect
    data object OpenTopics : HomeEffect
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    observeContent: ObserveContentUseCase,
    observeProgress: ObserveProgressUseCase,
    observeSettings: ObserveSettingsUseCase,
    observeSyncStatus: ObserveSyncStatusUseCase,
    private val syncContent: SyncContentUseCase,
    private val openTopic: OpenTopicUseCase,
    today: Today,
) : MviViewModel<HomeState, HomeIntent, HomeEffect>(HomeState()) {

    init {
        viewModelScope.launch {
            combine(observeContent(), observeProgress(), observeSettings()) { content, progress, settings ->
                Triple(content, progress, settings)
            }.collect { (content, progress, settings) ->
                val topics = content.topics.map { TopicProgress.of(it, content, progress) }
                val last = topics.firstOrNull { it.id == progress.lastTopic }
                reduce {
                    copy(
                        status = status.copy(loaded = true),
                        name = settings.name,
                        streak = StudyDays.streak(progress.studyDays, today()),
                        topics = topics,
                        continueTopic = last ?: topics.firstOrNull { it.questionCount > 0 },
                        started = last != null,
                        hasQuiz = content.quiz.isNotEmpty(),
                        firstQuestionId = (last ?: topics.firstOrNull { it.questionCount > 0 })
                            ?.let { content.questionsFor(it.id).firstOrNull()?.id },
                        toReview = content.questions.count { it.id in progress.learning },
                        setup = setOfNotNull(
                            SetupStep.InterviewDate.takeIf { settings.interviewDay != null },
                            SetupStep.Level.takeIf { settings.targetRole.isNotBlank() },
                            SetupStep.Reminder.takeIf { settings.dailyReminder },
                        ),
                        firstRun = progress.lastTopic == null && progress.studyDays.isEmpty() &&
                            progress.mastered.isEmpty() && progress.learning.isEmpty(),
                    )
                }
            }
        }
        viewModelScope.launch {
            observeSyncStatus().collect { reduce { copy(status = status.with(it)) } }
        }
    }

    override fun onIntent(intent: HomeIntent) {
        when (intent) {
            is HomeIntent.TopicClicked -> {
                val topic = current.topics.firstOrNull { it.id == intent.id } ?: return
                viewModelScope.launch { openTopic(topic.id) }
                // Topics without questions go straight to their notes.
                send(
                    if (topic.questionCount == 0) HomeEffect.OpenNotes(topic.id)
                    else HomeEffect.OpenTopic(topic.id)
                )
            }
            HomeIntent.StartFirstQuestionClicked -> {
                val topic = current.continueTopic ?: return
                val question = current.firstQuestionId ?: return
                viewModelScope.launch { openTopic(topic.id) }
                send(HomeEffect.OpenQuestion(question))
            }
            HomeIntent.SetupClicked -> send(HomeEffect.OpenProfile)
            HomeIntent.DailyQuizClicked -> send(HomeEffect.OpenDailyQuiz)
            HomeIntent.SeeAllClicked -> send(HomeEffect.OpenTopics)
            HomeIntent.Refresh -> viewModelScope.launch { syncContent(requested = true) }
        }
    }
}
