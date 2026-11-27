package com.smp.droidready.data

import com.smp.droidready.data.local.RoomContentDataSource
import com.smp.droidready.data.local.toDomain
import com.smp.droidready.data.local.toEntities
import com.smp.droidready.domain.model.Level
import com.smp.droidready.domain.model.Question
import com.smp.droidready.domain.model.QuizKind
import com.smp.droidready.domain.model.QuizQuestion
import com.smp.droidready.domain.model.StudyContent
import com.smp.droidready.domain.model.Topic
import com.smp.droidready.sampleContent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LocalContentTest {
    private val dao = FakeContentDao()
    private val source = RoomContentDataSource(dao)

    private val full = StudyContent(
        topics = listOf(Topic("a", 1, "A", "# A\n\nNotes.")),
        questions = listOf(
            Question(
                "q1", "a", "Text?", "Answer.", Level.Medium, listOf("junior", "senior"),
                "Why.", "Slip.", "2026-11-27", "Next?", "val x = \"[1, 2]\"",
            ),
            Question("q2", "a", "Bare?", "Answer.", null),
        ),
        quiz = listOf(
            QuizQuestion(
                "z1", "a", "Bug?", "a\nb", listOf("x, y", "\"z\""), 1, "Because.",
                listOf("junior"), QuizKind.Bug, "Why.", "Slip.", listOf(1, 2),
            ),
        ),
    )

    @Test
    fun everyFieldSurvivesStorage() {
        assertEquals(full, full.toEntities().toDomain())
    }

    @Test
    fun theDatabaseKeepsTheOrderOfTheContentFile() {
        val entities = full.toEntities()
        assertEquals(listOf(0, 1), entities.questions.map { it.position })
        assertEquals(listOf(0), entities.quiz.map { it.position })
    }

    @Test
    fun theSourceIsEmptyUntilContentIsStored() = runTest {
        assertTrue(source.isEmpty())
        source.replace(full)
        assertFalse(source.isEmpty())
        assertEquals(full, source.content.first())
    }

    @Test
    fun newContentUpdatesWhatStaysAndRemovesWhatIsGone() = runTest {
        source.replace(sampleContent)
        val next = sampleContent.copy(
            topics = sampleContent.topics.take(1).map { it.copy(title = "Renamed") },
            questions = sampleContent.questions.take(1),
            quiz = emptyList(),
        )

        source.replace(next)

        assertEquals(next, source.content.first())
    }

    @Test
    fun manyRemovalsAreSplitForOlderDatabases() = runTest {
        // Old SQLite versions limit how many values one statement can take.
        val many = full.copy(
            questions = (1..1_201).map { Question("q$it", "a", "?", ".", null) },
        )
        source.replace(many)
        dao.deleteSizes.clear()

        source.replace(full.copy(questions = emptyList()))

        assertEquals(listOf(500, 500, 201), dao.deleteSizes)
    }
}
