package com.smp.droidready.data.remote

import com.smp.droidready.domain.model.Level
import com.smp.droidready.domain.model.Question
import com.smp.droidready.domain.model.QuizKind
import com.smp.droidready.domain.model.QuizQuestion
import com.smp.droidready.domain.model.StudyContent
import com.smp.droidready.domain.model.Topic

/**
 * Converts a download to domain models, rejecting anything the app couldn't show
 * correctly. A rejected file leaves the saved content in place.
 */
fun ContentDto.toDomain(): StudyContent {
    require(topics.isNotEmpty()) { "The content has no topics" }
    require(questions.isNotEmpty()) { "The content has no questions" }
    val topicIds = topics.map { it.id }.toSet()
    require(topicIds.size == topics.size) { "Duplicate topic id" }
    require(questions.map { it.id }.toSet().size == questions.size) { "Duplicate question id" }
    require(quiz.map { it.id }.toSet().size == quiz.size) { "Duplicate quiz id" }
    require(questions.all { it.topic in topicIds }) { "A question has an unknown topic" }
    require(quiz.all { it.topic in topicIds }) { "A quiz question has an unknown topic" }
    require(quiz.all { it.options.size >= 2 && it.answer in it.options.indices }) {
        "A quiz question has no valid answer"
    }
    return StudyContent(
        topics = topics.map { Topic(it.id, it.number, it.title, it.notes) }.sortedBy { it.number },
        questions = questions.map {
            Question(
                it.id, it.topic, it.text, it.answer, it.level?.let(Level::of),
                it.tracks, it.why, it.mistake, it.reviewed, it.followUp, it.code,
            )
        },
        quiz = quiz.map {
            QuizQuestion(
                it.id, it.topic, it.question, it.code, it.options, it.answer, it.explanation,
                it.tracks, quizKind(it.kind), it.why, it.mistake,
                // A line the code doesn't have could never be tapped: use the options.
                it.bugLines.takeIf { lines ->
                    val count = it.code?.lines()?.size ?: 0
                    lines.all { line -> line in 1..count }
                }.orEmpty(),
            )
        },
    )
}

/** A kind this version doesn't know is shown as an ordinary question. */
fun quizKind(name: String?): QuizKind =
    QuizKind.entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: QuizKind.Concept
