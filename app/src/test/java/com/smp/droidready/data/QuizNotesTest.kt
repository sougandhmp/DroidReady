package com.smp.droidready.data

import com.smp.droidready.data.local.toDomain
import com.smp.droidready.data.local.toEntities
import com.smp.droidready.data.remote.ContentDto
import com.smp.droidready.data.remote.toDomain
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuizNotesTest {
    private fun download(quizExtra: String) = Json.decodeFromString<ContentDto>(
        """{"schemaVersion":1,"version":1,
            "topics":[{"id":"kotlin","number":1,"title":"Kotlin","notes":"# Kotlin"}],
            "questions":[{"id":"q","topic":"kotlin","text":"?","answer":"a"}],
            "quiz":[{"id":"z","topic":"kotlin","question":"?","options":["a","b"],"answer":0,
                     "explanation":"e"$quizExtra}]}"""
    ).toDomain()

    @Test
    fun quizNotesSurviveDownloadAndStorage() {
        val stored = download(""","why":"W.","mistake":"M."""").toEntities().toDomain()
        val quiz = stored.quiz.single()
        assertEquals("W." to "M.", quiz.whyAsked to quiz.commonMistake)
    }

    @Test
    fun bugLinesSurviveStorageAndImpossibleOnesFallBackToOptions() {
        fun quiz(lines: String) =
            download(""","code":"a\nb","kind":"bug","bugLines":$lines""").toEntities()
                .toDomain().quiz.single()
        assertEquals(listOf(2), quiz("[2]").bugLines)
        assertEquals(emptyList<Int>(), quiz("[3]").bugLines)
        assertEquals(emptyList<Int>(), download("").quiz.single().bugLines)
    }

    @Test
    fun olderContentWithoutQuizNotesStillLoads() {
        val quiz = download("").toEntities().toDomain().quiz.single()
        assertNull(quiz.whyAsked)
        assertNull(quiz.commonMistake)
    }
}
