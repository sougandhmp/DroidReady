package com.smp.droidready.domain.model

/** One subject in the guide. [notes] is its study material in Markdown. */
data class Topic(val id: String, val number: Int, val title: String, val notes: String)

/** An open interview question with its model answer. */
data class Question(
    val id: String,
    val topicId: String,
    val text: String,
    val answer: String,
    val level: Level?,
    /** Filters such as "junior" or "system-design". New values need no app update. */
    val tracks: List<String> = emptyList(),
    val whyAsked: String? = null,
    val commonMistake: String? = null,
    /** The day a person last checked the answer, as YYYY-MM-DD. Null if never. */
    val reviewed: String? = null,
    val followUp: String? = null,
    /** A Kotlin sample that goes with the answer. */
    val code: String? = null,
)

enum class Level {
    Easy, Medium, Hard;

    companion object {
        fun of(name: String): Level? = entries.firstOrNull { it.name.equals(name.trim(), true) }
    }
}

/** A multiple-choice question. */
data class QuizQuestion(
    val id: String,
    val topicId: String,
    val question: String,
    val code: String?,
    val options: List<String>,
    /** Zero-based index into [options]. */
    val answer: Int,
    val explanation: String,
    val tracks: List<String> = emptyList(),
    val kind: QuizKind = QuizKind.Concept,
    val whyAsked: String? = null,
    val commonMistake: String? = null,
    /** For a bug question: the lines of [code] that count as finding it, from 1. */
    val bugLines: List<Int> = emptyList(),
) {
    /** True if the user answers by tapping a line instead of choosing an option. */
    val answeredByLine: Boolean get() = bugLines.isNotEmpty() && code != null
}

enum class QuizKind { Concept, Output, Bug }

data class StudyContent(
    val topics: List<Topic> = emptyList(),
    val questions: List<Question> = emptyList(),
    val quiz: List<QuizQuestion> = emptyList(),
) {
    val isEmpty: Boolean get() = topics.isEmpty()

    fun topic(id: String?): Topic? = topics.firstOrNull { it.id == id }

    fun questionsFor(topicId: String): List<Question> = questions.filter { it.topicId == topicId }
}
