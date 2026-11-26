package com.smp.droidready.domain

import com.smp.droidready.domain.model.QuizQuestion
import com.smp.droidready.domain.usecase.BuildQuizUseCase
import com.smp.droidready.domain.usecase.StudyDays
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class StudyTest {
    private val buildQuiz = BuildQuizUseCase()
    private val bank = (0 until 12).map {
        QuizQuestion("q$it", "topic${it % 6}", "?", null, listOf("a", "b", "c", "right"), 3, "e")
    }

    @Test
    fun shufflingKeepsTheCorrectAnswer() {
        repeat(20) { seed ->
            buildQuiz(bank, null, seed.toLong()).forEach {
                assertEquals("right", it.options[it.answer])
            }
        }
    }

    @Test
    fun mixedQuizCoversDifferentTopicsAndIsRepeatable() {
        val quiz = buildQuiz(bank, null, 7)
        assertEquals(BuildQuizUseCase.SIZE, quiz.map { it.topicId }.distinct().size)
        assertEquals(quiz, buildQuiz(bank, null, 7))
    }

    @Test
    fun topicQuizUsesOnlyThatTopic() {
        val quiz = buildQuiz(bank, "topic1", 1)
        assertEquals(listOf("q1", "q7"), quiz.map { it.id }.sorted())
    }

    @Test
    fun trackQuizUsesOnlyThatTrack() {
        val tracked = bank.mapIndexed { i, q ->
            q.copy(tracks = if (i % 3 == 0) listOf("senior", "system-design") else listOf("junior"))
        }
        val senior = buildQuiz(tracked, null, 3, track = "senior")
        assertEquals(listOf("q0", "q3", "q6", "q9"), senior.map { it.id }.sorted())
        val topic = buildQuiz(tracked, "topic1", 3, track = "junior")
        assertEquals(listOf("q1", "q7"), topic.map { it.id }.sorted())
        assertEquals(emptyList<QuizQuestion>(), buildQuiz(tracked, "topic1", 3, track = "senior"))
    }

    @Test
    fun streakSurvivesUntilADayIsMissed() {
        val days = setOf(10L, 11L, 12L)
        assertEquals(3, StudyDays.streak(days, 12))
        assertEquals(3, StudyDays.streak(days, 13))
        assertEquals(0, StudyDays.streak(days, 14))
    }

    @Test
    fun weekStartsOnMonday() {
        // 1 January 1970 was a Thursday, so that week began on day -3.
        assertEquals((-3L..3L).toList(), StudyDays.week(0))
        assertEquals(4L, StudyDays.week(4).first())
    }

    @Test
    fun todayUsesTheLocalTimeZone() {
        val lateUtc = 23 * 3_600_000L
        assertEquals(0, StudyDays.today(lateUtc, TimeZone.getTimeZone("UTC")))
        assertEquals(1, StudyDays.today(lateUtc, TimeZone.getTimeZone("GMT+02:00")))
    }
}
