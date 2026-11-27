package com.smp.droidready.presentation

import androidx.lifecycle.SavedStateHandle
import com.smp.droidready.FakeContentRepository
import com.smp.droidready.FakeDevice
import com.smp.droidready.FakeSettingsRepository
import com.smp.droidready.FakeStudyRepository
import com.smp.droidready.MainDispatcherExtension
import com.smp.droidready.case
import com.smp.droidready.domain.model.QuizQuestion
import com.smp.droidready.domain.model.StudyContent
import com.smp.droidready.domain.usecase.BuildQuizUseCase
import com.smp.droidready.domain.usecase.ObserveContentUseCase
import com.smp.droidready.domain.usecase.ObserveProgressUseCase
import com.smp.droidready.domain.usecase.ObserveSettingsUseCase
import com.smp.droidready.domain.usecase.ObserveSyncStatusUseCase
import com.smp.droidready.domain.usecase.RecordQuizAnswerUseCase
import com.smp.droidready.domain.usecase.SyncContentUseCase
import com.smp.droidready.domain.usecase.Today
import com.smp.droidready.domain.usecase.WeakTopicsUseCase
import com.smp.droidready.presentation.navigation.QuizKey
import com.smp.droidready.presentation.quiz.QuizEffect
import com.smp.droidready.presentation.quiz.QuizIntent
import com.smp.droidready.presentation.quiz.QuizState
import com.smp.droidready.presentation.quiz.QuizViewModel
import java.net.URLDecoder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource

class QuizViewModelTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val content = FakeContentRepository()
    private val study = FakeStudyRepository()
    private val settings = FakeSettingsRepository()
    private val device = FakeDevice()
    private val today = Today { 100 }

    private fun quiz(savedState: SavedStateHandle = SavedStateHandle()) = QuizViewModel(
        QuizKey(), savedState, ObserveContentUseCase(content), ObserveSyncStatusUseCase(content),
        ObserveProgressUseCase(study), ObserveSettingsUseCase(settings), WeakTopicsUseCase(),
        BuildQuizUseCase(), RecordQuizAnswerUseCase(study, today, device),
        SyncContentUseCase(content, settings, device, device), today,
    )

    /** Options are shuffled, so the right one is found by the question's own answer. */
    private fun QuizViewModel.answer(right: Boolean) {
        val question = state.value.question!!
        onIntent(QuizIntent.Pick(if (right) question.answer else 1 - question.answer))
    }

    /** [deck] is each question's topic in order; [answers] is r (right) or w (wrong). */
    @ParameterizedTest(name = "topics {0} answered {1}: missed {2}")
    @CsvSource(
        "'a b', 'rr', ''",
        "'a b c', 'rwr', 'b'",
        "'a b b', 'www', 'b a'",
        "'a b c c b c', 'wwwwww', 'c b a'",
        "'a b', 'w', 'a'",
        "'a b', '', ''",
    )
    fun theMissedTopicsAreListedMostMissedFirst(deck: String, answers: String, missed: String) {
        val state = QuizState(
            deck = deck.split(' ').mapIndexed { index, topic ->
                QuizQuestion("$index", topic, "?", null, listOf("x", "y"), 0, "e")
            },
            answers = answers.map { it == 'r' },
        )

        assertEquals(missed.split(' ').filter { it.isNotEmpty() }, state.missedTopics)
    }

    @Test
    fun eachAnswerIsKeptThroughProcessDeathUntilPractisingAgain() {
        val saved = SavedStateHandle()
        val viewModel = quiz(saved)
        val pattern = listOf(true, false, true)

        pattern.forEach {
            viewModel.answer(it)
            assertEquals(it, viewModel.state.value.isCorrect)
            viewModel.onIntent(QuizIntent.Next)
        }

        with(viewModel.state.value) {
            assertTrue(finished)
            assertEquals(pattern, answers)
            assertEquals(2, score)
        }
        assertEquals(pattern, quiz(saved).state.value.answers)

        viewModel.onIntent(QuizIntent.PracticeAgain)

        assertEquals(emptyList<Boolean>(), viewModel.state.value.answers)
        assertEquals(0 to 0, viewModel.state.value.index to viewModel.state.value.score)
        assertEquals(emptyList<Boolean>(), quiz(saved).state.value.answers)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("ignoredIntents")
    fun anActionThatDoesNotFitTheQuestionChangesNothing(intent: QuizIntent) {
        val viewModel = quiz()
        val before = viewModel.state.value

        viewModel.onIntent(intent)

        assertEquals(before, viewModel.state.value)
        assertEquals(emptyList<Pair<String, Boolean>>(), study.quizAnswers)
    }

    @Test
    fun aQuizQuestionCanBeReportedOrTheReportDismissed() = runTest {
        val viewModel = quiz()
        viewModel.onIntent(QuizIntent.ReportProblem)
        assertTrue(viewModel.state.value.reporting)
        viewModel.onIntent(QuizIntent.ReportDismissed)
        assertFalse(viewModel.state.value.reporting)

        viewModel.onIntent(QuizIntent.ReportProblem)
        val question = viewModel.state.value.question!!
        viewModel.onIntent(QuizIntent.ReportSubmitted(ReportReason.Wrong, "Check it."))

        assertFalse(viewModel.state.value.reporting)
        val url = (viewModel.effects.first() as QuizEffect.OpenLink).url
        val body = URLDecoder.decode(url.substringAfter("&body="), "UTF-8")
        listOf("`quiz-${question.id}`", "Kotlin", question.question, "The answer is wrong", "Check it.")
            .forEach { assertTrue(it in body, "$it is missing from $body") }
    }

    /** With no question on screen there is nothing to report, so only Close asks for anything. */
    @Test
    fun anEmptyQuizHasNothingToAnswerOrReportAndCanBeClosed() = runTest {
        content.content.value = StudyContent()
        val viewModel = quiz()

        viewModel.onIntent(QuizIntent.ReportSubmitted(ReportReason.Wrong, ""))
        viewModel.onIntent(QuizIntent.SelectLine(1))
        viewModel.onIntent(QuizIntent.Pick(0))
        viewModel.onIntent(QuizIntent.CloseClicked)

        assertFalse(viewModel.state.value.isCorrect)
        assertNull(viewModel.state.value.picked)
        assertEquals(QuizEffect.Close, viewModel.effects.first())
    }

    companion object {
        @JvmStatic
        fun ignoredIntents() = listOf(
            case("next before answering", QuizIntent.Next),
            case("an option that isn't there", QuizIntent.Pick(2)),
            case("a negative option", QuizIntent.Pick(-1)),
            case("a line on an option question", QuizIntent.SelectLine(1)),
            case("checking a line on an option question", QuizIntent.CheckLine),
        )
    }
}
