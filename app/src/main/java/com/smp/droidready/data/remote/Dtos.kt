package com.smp.droidready.data.remote

import kotlinx.serialization.Serializable

/** `version.json`: the small file checked before downloading anything larger. */
@Serializable
data class VersionDto(val schemaVersion: Int, val version: Int, val sha256: String)

/** `questions.json`: everything the app shows. */
@Serializable
data class ContentDto(
    val schemaVersion: Int,
    val version: Int,
    val topics: List<TopicDto>,
    val questions: List<QuestionDto>,
    val quiz: List<QuizDto> = emptyList(),
)

@Serializable
data class TopicDto(val id: String, val number: Int, val title: String, val notes: String)

@Serializable
data class QuestionDto(
    val id: String,
    val topic: String,
    val text: String,
    val answer: String,
    val level: String? = null,
    val tracks: List<String> = emptyList(),
    val why: String? = null,
    val mistake: String? = null,
    val reviewed: String? = null,
    val followUp: String? = null,
    val code: String? = null,
)

@Serializable
data class QuizDto(
    val id: String,
    val topic: String,
    val question: String,
    val code: String? = null,
    val options: List<String>,
    val answer: Int,
    val explanation: String,
    val tracks: List<String> = emptyList(),
    val kind: String? = null,
    val why: String? = null,
    val mistake: String? = null,
    val bugLines: List<Int> = emptyList(),
)
