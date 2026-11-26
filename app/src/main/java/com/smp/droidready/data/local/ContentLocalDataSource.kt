package com.smp.droidready.data.local

import javax.inject.Inject
import com.smp.droidready.data.remote.quizKind
import com.smp.droidready.domain.model.Level
import com.smp.droidready.domain.model.Question
import com.smp.droidready.domain.model.QuizQuestion
import com.smp.droidready.domain.model.StudyContent
import com.smp.droidready.domain.model.Topic
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

interface ContentLocalDataSource {
    val content: Flow<StudyContent>

    suspend fun isEmpty(): Boolean

    suspend fun replace(content: StudyContent)
}

class RoomContentDataSource @Inject constructor(private val dao: ContentDao) : ContentLocalDataSource {
    override val content: Flow<StudyContent> = dao.changes().map { dao.snapshot().toDomain() }

    override suspend fun isEmpty(): Boolean = dao.topicCount() == 0

    override suspend fun replace(content: StudyContent) = dao.replace(content.toEntities())
}

private val strings = ListSerializer(String.serializer())
private val numbers = ListSerializer(Int.serializer())

fun StudyContent.toEntities() = ContentSnapshot(
    topics = topics.map { TopicEntity(it.id, it.number, it.title, it.notes) },
    questions = questions.mapIndexed { i, q ->
        QuestionEntity(
            q.id, q.topicId, i, q.text, q.answer, q.level?.name,
            Json.encodeToString(strings, q.tracks), q.whyAsked, q.commonMistake, q.reviewed,
            q.followUp, q.code,
        )
    },
    quiz = quiz.mapIndexed { i, q ->
        QuizQuestionEntity(
            q.id, q.topicId, i, q.question, q.code,
            Json.encodeToString(strings, q.options), q.answer, q.explanation,
            Json.encodeToString(strings, q.tracks), q.kind.name, q.whyAsked, q.commonMistake,
            Json.encodeToString(numbers, q.bugLines),
        )
    },
)

fun ContentSnapshot.toDomain() = StudyContent(
    topics = topics.map { Topic(it.id, it.number, it.title, it.notes) },
    questions = questions.map {
        Question(
            it.id, it.topicId, it.text, it.answer, it.level?.let(Level::of),
            Json.decodeFromString(strings, it.tracks), it.why, it.mistake, it.reviewed,
            it.followUp, it.code,
        )
    },
    quiz = quiz.map {
        QuizQuestion(
            it.id, it.topicId, it.question, it.code,
            Json.decodeFromString(strings, it.options), it.answer, it.explanation,
            Json.decodeFromString(strings, it.tracks), quizKind(it.kind), it.why, it.mistake,
            Json.decodeFromString(numbers, it.bugLines),
        )
    },
)
