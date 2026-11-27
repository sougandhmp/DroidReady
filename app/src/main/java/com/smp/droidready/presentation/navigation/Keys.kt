package com.smp.droidready.presentation.navigation

import androidx.navigation3.runtime.NavKey
import com.smp.droidready.domain.model.Level
import kotlinx.serialization.Serializable

/** The screens that start a history of their own. */
sealed interface TabKey : NavKey

@Serializable
data object HomeKey : TabKey

@Serializable
data object TopicsKey : TabKey

@Serializable
data object SavedKey : TabKey

@Serializable
data object ProfileKey : TabKey

/** Daily 5 when there is no topic. A new [visit] opens a new quiz screen. */
@Serializable
data class QuizKey(
    val topicId: String? = null,
    val track: String? = null,
    val visit: Long = 0,
) : NavKey

@Serializable
data class TopicKey(val topicId: String, val track: String? = null) : NavKey

/** The notes of a topic, opened at [block]. */
@Serializable
data class ReaderKey(val topicId: String, val block: Int = 0) : NavKey

/**
 * A question. The screen moves on to other questions by itself, so each opening has its
 * own [visit]: choosing the same question again then starts at that question.
 *
 * A [standalone] question fills the window. Others were chosen from a list, which stays
 * beside them when the window has room.
 */
@Serializable
data class QuestionKey(
    val questionId: String,
    val level: Level? = null,
    val track: String? = null,
    val standalone: Boolean = false,
    val visit: Long = System.nanoTime(),
    /** Several levels from the Topic filter. Empty means [level] alone, or every level. */
    val levels: List<Level> = emptyList(),
) : NavKey
